package com.iwms.service;

import com.iwms.config.RabbitMQConfig;
import com.iwms.dto.InventoryAdjustmentRequest;
import com.iwms.entity.Inventory;
import com.iwms.entity.Product;
import com.iwms.entity.Warehouse;
import com.iwms.repository.InventoryRepository;
import com.iwms.repository.ProductRepository;
import com.iwms.repository.WarehouseRepository;
import com.iwms.repository.StockTransactionRepository;
import com.iwms.entity.StockTransaction;
import com.iwms.entity.User;
import org.springframework.security.core.context.SecurityContextHolder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.LocalDate;

@Service
public class InventoryService {
    private static final Logger logger = LoggerFactory.getLogger(InventoryService.class);

    private final InventoryRepository inventoryRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final RabbitTemplate rabbitTemplate;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;
    private final StockTransactionRepository stockTransactionRepository;

    public InventoryService(InventoryRepository inventoryRepository, ProductRepository productRepository,
                            WarehouseRepository warehouseRepository, Optional<RabbitTemplate> rabbitTemplateProvider,
                            AuditLogService auditLogService, NotificationService notificationService,
                            StockTransactionRepository stockTransactionRepository) {
        this.inventoryRepository = inventoryRepository;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.rabbitTemplate = rabbitTemplateProvider.orElse(null);
        this.auditLogService = auditLogService;
        this.notificationService = notificationService;
        this.stockTransactionRepository = stockTransactionRepository;
    }

    public List<Inventory> getAllInventory() {
        return inventoryRepository.findAll();
    }

    public List<Inventory> getInventoryByWarehouse(Long warehouseId) {
        return inventoryRepository.findByWarehouseId(warehouseId);
    }

    @Transactional
    public Inventory adjustInventory(InventoryAdjustmentRequest request) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof User user
                && user.getWarehouse() != null
                && (user.getRole() == com.iwms.entity.Role.WAREHOUSE_MANAGER
                || user.getRole() == com.iwms.entity.Role.WAREHOUSE_STAFF)
                && !user.getWarehouse().getId().equals(request.getWarehouseId())) {
            throw new RuntimeException("You can only adjust inventory in your assigned warehouse");
        }
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()
                && stockTransactionRepository.existsByIdempotencyKey(request.getIdempotencyKey())) {
            throw new RuntimeException("Duplicate stock transaction: idempotency key has already been used");
        }
        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new RuntimeException("Product not found"));
        if ("SUBTRACT".equalsIgnoreCase(request.getType())
                && product.getExpiryDate() != null
                && !product.getExpiryDate().isAfter(LocalDate.now())) {
            throw new RuntimeException("Expired products cannot be issued");
        }

        Warehouse warehouse = warehouseRepository.findById(request.getWarehouseId())
                .orElseThrow(() -> new RuntimeException("Warehouse not found"));

        Optional<Inventory> optInv = inventoryRepository.findByProductIdAndWarehouseId(
                request.getProductId(), request.getWarehouseId());

        Inventory inventory;
        int oldQuantity = 0;
        if (optInv.isPresent()) {
            inventory = optInv.get();
            oldQuantity = inventory.getQuantity();
            if ("SET".equalsIgnoreCase(request.getType())) {
                inventory.setQuantity(request.getQuantity());
            } else if ("ADD".equalsIgnoreCase(request.getType())) {
                inventory.setQuantity(inventory.getQuantity() + request.getQuantity());
            } else if ("SUBTRACT".equalsIgnoreCase(request.getType())) {
                inventory.setQuantity(inventory.getQuantity() - request.getQuantity());
            }
        } else {
            int initialQty = 0;
            if ("SET".equalsIgnoreCase(request.getType()) || "ADD".equalsIgnoreCase(request.getType())) {
                initialQty = request.getQuantity();
            } else if ("SUBTRACT".equalsIgnoreCase(request.getType())) {
                initialQty = -request.getQuantity();
            }
            inventory = Inventory.builder()
                    .product(product)
                    .warehouse(warehouse)
                    .quantity(initialQty)
                    .reorderLevel(request.getReorderLevel() != null ? request.getReorderLevel() : 10)
                    .build();
        }

        if (request.getReorderLevel() != null) {
            inventory.setReorderLevel(request.getReorderLevel());
        }

        // Validate stock level is not negative
        if (inventory.getQuantity() < 0) {
            throw new RuntimeException("Stock level cannot be negative. Current stock: " + oldQuantity);
        }

        long warehouseUsedStock = inventoryRepository.findByWarehouseId(warehouse.getId()).stream()
                .mapToInt(i -> i.getId() != null && i.getId().equals(inventory.getId()) ? inventory.getQuantity() : i.getQuantity())
                .sum();
        if (warehouseUsedStock > warehouse.getCapacity()) {
            throw new RuntimeException("Warehouse capacity exceeded. Capacity: " + warehouse.getCapacity());
        }

        Inventory savedInventory = inventoryRepository.save(inventory);

        User employee = null;
        if (authentication != null && authentication.getPrincipal() instanceof User userPrincipal) {
            employee = userPrincipal;
        }
        String transactionType = "SET".equalsIgnoreCase(request.getType()) ? "ADJUSTMENT"
                : ("ADD".equalsIgnoreCase(request.getType()) ? "INWARD" : "OUTWARD");
        stockTransactionRepository.save(StockTransaction.builder()
                .transactionId("TX-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase())
                .product(product)
                .warehouse(warehouse)
                .quantity(request.getQuantity())
                .type(transactionType)
                .reason(request.getReason())
                .idempotencyKey(request.getIdempotencyKey())
                .employee(employee)
                .build());

        String logMsg = String.format("Adjusted product %s in warehouse %s. Type: %s, Qty Delta: %d, New Qty: %d",
                product.getName(), warehouse.getName(), request.getType(), request.getQuantity(), savedInventory.getQuantity());
        auditLogService.log("INVENTORY_ADJUST", logMsg);

        // Check for low stock alert
        checkLowStockAndNotify(savedInventory);

        return savedInventory;
    }

    private void checkLowStockAndNotify(Inventory inventory) {
        int minimumStock = inventory.getProduct().getMinimumStock() == null
                ? 0 : inventory.getProduct().getMinimumStock();
        int threshold = Math.max(inventory.getReorderLevel(), minimumStock);
        if (inventory.getQuantity() <= threshold) {
            String warningMessage = String.format("ALERT: Low stock for SKU %s (%s) at Warehouse %s. Current stock: %d (Reorder level: %d)",
                    inventory.getProduct().getSku(), inventory.getProduct().getName(),
                    inventory.getWarehouse().getName(), inventory.getQuantity(), inventory.getReorderLevel());
            
            logger.warn(warningMessage);
            notificationService.createLowStockAlert(inventory);
            
            // Real-time broadcast
            try {
                notificationService.broadcast("LOW_STOCK", warningMessage);
            } catch (Exception e) {
                logger.warn("SSE broadcast failed: {}", e.getMessage());
            }

            if (rabbitTemplate != null) {
                try {
                    rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_NAME, RabbitMQConfig.ROUTING_KEY, warningMessage);
                    logger.info("Sent low-stock AMQP warning message to RabbitMQ.");
                } catch (Exception e) {
                    logger.warn("Could not dispatch low-stock notification over AMQP (RabbitMQ offline): {}", e.getMessage());
                }
            }
        } else {
            notificationService.resolveLowStockAlert(inventory);
        }
    }

    public List<Inventory> getLowStockItems() {
        return inventoryRepository.findLowStockItems();
    }

    // Product Catalog CRUD
    @Transactional
    public Product createProduct(Product product) {
        if (productRepository.existsBySku(product.getSku())) {
            throw new RuntimeException("Product SKU already exists");
        }
        Product savedProduct = productRepository.save(product);
        auditLogService.log("PRODUCT_CREATE", "Created product: " + savedProduct.getName() + " with SKU: " + savedProduct.getSku());
        return savedProduct;
    }

    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    public Product getProductByBarcode(String barcode) {
        return productRepository.findByBarcode(barcode)
                .orElseThrow(() -> new RuntimeException("Product with scanned barcode not found: " + barcode));
    }

    @Transactional
    public Product updateProduct(Long id, Product updates) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));
        product.setName(updates.getName());
        product.setSku(updates.getSku());
        product.setDescription(updates.getDescription());
        product.setPrice(updates.getPrice());
        product.setPurchasePrice(updates.getPurchasePrice());
        product.setSellingPrice(updates.getSellingPrice());
        product.setCategory(updates.getCategory());
        product.setBarcode(updates.getBarcode());
        product.setMinimumStock(updates.getMinimumStock());
        product.setMaximumStock(updates.getMaximumStock());
        product.setExpiryDate(updates.getExpiryDate());
        product.setActive(updates.getActive());
        Product saved = productRepository.save(product);
        auditLogService.log("PRODUCT_UPDATE", "Updated product: " + saved.getName());
        return saved;
    }

    @Transactional
    public void deactivateProduct(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));
        product.setActive(false);
        productRepository.save(product);
        auditLogService.log("PRODUCT_DEACTIVATE", "Deactivated product: " + product.getName());
    }
}
