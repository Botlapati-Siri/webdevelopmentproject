package com.iwms.service;

import com.iwms.entity.Inventory;
import com.iwms.entity.SalesOrder;
import com.iwms.repository.ProductRepository;
import com.iwms.repository.InventoryRepository;
import com.iwms.repository.PurchaseOrderRepository;
import com.iwms.repository.SalesOrderRepository;
import com.iwms.repository.WarehouseRepository;
import com.iwms.repository.AuditLogRepository;
import com.iwms.repository.StockTransactionRepository;
import com.iwms.repository.CategoryRepository;
import com.iwms.repository.SupplierRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.time.LocalDate;
import com.iwms.entity.Product;
import com.iwms.entity.PurchaseOrderStatus;
import com.iwms.entity.StockTransaction;

@Service
public class ReportService {

    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SalesOrderRepository salesOrderRepository;
    private final WarehouseRepository warehouseRepository;
    private final AuditLogRepository auditLogRepository;
    private final StockTransactionRepository stockTransactionRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;

    public ReportService(ProductRepository productRepository, InventoryRepository inventoryRepository,
                         PurchaseOrderRepository purchaseOrderRepository, SalesOrderRepository salesOrderRepository,
                         WarehouseRepository warehouseRepository, AuditLogRepository auditLogRepository,
                         StockTransactionRepository stockTransactionRepository,
                         CategoryRepository categoryRepository, SupplierRepository supplierRepository) {
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.salesOrderRepository = salesOrderRepository;
        this.warehouseRepository = warehouseRepository;
        this.auditLogRepository = auditLogRepository;
        this.stockTransactionRepository = stockTransactionRepository;
        this.categoryRepository = categoryRepository;
        this.supplierRepository = supplierRepository;
    }

    public Map<String, Object> getDashboardStats() {
        Map<String, Object> stats = new HashMap<>();

        stats.put("totalProducts", productRepository.count());
        stats.put("totalCategories", categoryRepository.count());
        stats.put("totalSuppliers", supplierRepository.count());
        stats.put("totalWarehouses", warehouseRepository.count());
        stats.put("totalPurchaseOrders", purchaseOrderRepository.count());
        stats.put("totalSalesOrders", salesOrderRepository.count());

        // Calculate total inventory items
        List<Inventory> allInventory = inventoryRepository.findAll();
        long totalStockCount = allInventory.stream()
                .mapToLong(Inventory::getQuantity)
                .sum();
        stats.put("totalStockQuantity", totalStockCount);

        // Low stock item count
        long lowStockCount = inventoryRepository.findLowStockItems().size();
        stats.put("lowStockCount", lowStockCount);

        // Total sales revenue
        List<SalesOrder> salesOrders = salesOrderRepository.findAll();
        BigDecimal totalRevenue = salesOrders.stream()
                .map(SalesOrder::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        stats.put("totalRevenue", totalRevenue);

        // Group stock value per category
        Map<String, BigDecimal> categoryValueMap = new HashMap<>();
        // Group stock quantity per warehouse
        Map<String, Long> warehouseStockMap = new HashMap<>();

        for (Inventory inv : allInventory) {
            String category = inv.getProduct().getCategory();
            BigDecimal unitPrice = inv.getProduct().getPrice();
            BigDecimal totalValue = unitPrice.multiply(BigDecimal.valueOf(inv.getQuantity()));

            categoryValueMap.put(category, categoryValueMap.getOrDefault(category, BigDecimal.ZERO).add(totalValue));

            String warehouseName = inv.getWarehouse().getName();
            warehouseStockMap.put(warehouseName, warehouseStockMap.getOrDefault(warehouseName, 0L) + inv.getQuantity());
        }

        stats.put("categoryStockValue", categoryValueMap);
        stats.put("warehouseStockDistribution", warehouseStockMap);

        long pendingPurchaseOrders = purchaseOrderRepository.findAll().stream()
                .filter(order -> order.getStatus() == PurchaseOrderStatus.PENDING)
                .count();
        stats.put("pendingPurchaseOrders", pendingPurchaseOrders);

        Map<String, Long> purchaseOrderStatusCounts = new HashMap<>();
        for (com.iwms.entity.PurchaseOrder order : purchaseOrderRepository.findAll()) {
            String status = order.getStatus().name();
            purchaseOrderStatusCounts.put(status,
                    purchaseOrderStatusCounts.getOrDefault(status, 0L) + 1);
        }
        stats.put("purchaseOrderStatusCounts", purchaseOrderStatusCounts);

        BigDecimal inventoryValue = allInventory.stream()
                .map(inventory -> inventory.getProduct().getPrice()
                        .multiply(BigDecimal.valueOf(inventory.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        stats.put("inventoryValue", inventoryValue);

        LocalDate today = LocalDate.now();
        long expiringProducts = productRepository.findAll().stream()
                .filter(product -> product.getExpiryDate() != null)
                .filter(product -> !product.getExpiryDate().isAfter(today.plusDays(30)))
                .count();
        stats.put("expiringProducts", expiringProducts);

        // Recent audit activities (limit to 10 logs)
        stats.put("recentActivities", auditLogRepository.findAllByOrderByTimestampDesc().stream().limit(10).toList());

        return stats;
    }

    public Map<String, Object> getStockMovement() {
        Map<String, Object> result = new HashMap<>();
        Map<String, Long> inward = new HashMap<>();
        Map<String, Long> outward = new HashMap<>();
        for (StockTransaction transaction : stockTransactionRepository.findAllByOrderByCreatedAtDesc()) {
            String month = transaction.getCreatedAt().toLocalDate().toString().substring(0, 7);
            if ("INWARD".equals(transaction.getType())) {
                inward.put(month, inward.getOrDefault(month, 0L) + transaction.getQuantity());
            } else if ("OUTWARD".equals(transaction.getType())) {
                outward.put(month, outward.getOrDefault(month, 0L) + transaction.getQuantity());
            }
        }
        result.put("inward", inward);
        result.put("outward", outward);
        return result;
    }

    public Map<String, Object> getStockPrediction() {
        Map<String, Object> result = new HashMap<>();
        List<Map<String, Object>> predictions = new ArrayList<>();
        for (Product product : productRepository.findAll()) {
            List<StockTransaction> history = stockTransactionRepository.findAllByOrderByCreatedAtDesc().stream()
                    .filter(t -> t.getProduct().getId().equals(product.getId()) && "OUTWARD".equals(t.getType()))
                    .limit(30)
                    .toList();
            if (history.isEmpty()) {
                Map<String, Object> item = new HashMap<>();
                item.put("productId", product.getId());
                item.put("productName", product.getName());
                item.put("predictedDemand", 0);
                item.put("status", "INSUFFICIENT_HISTORY");
                predictions.add(item);
                continue;
            }
            int average = (int) Math.round(history.stream().mapToInt(StockTransaction::getQuantity).average().orElse(0));
            Map<String, Object> item = new HashMap<>();
            item.put("productId", product.getId());
            item.put("productName", product.getName());
            item.put("predictedDemand", average);
            item.put("status", "AVAILABLE");
            predictions.add(item);
        }
        result.put("predictions", predictions);
        return result;
    }

    public List<Map<String, Object>> getReorderSuggestions() {
        List<Map<String, Object>> suggestions = new ArrayList<>();
        for (Inventory inventory : inventoryRepository.findLowStockItems()) {
            int outstanding = purchaseOrderRepository.findAll().stream()
                    .filter(po -> po.getStatus() == PurchaseOrderStatus.APPROVED
                            || po.getStatus() == PurchaseOrderStatus.ORDERED
                            || po.getStatus() == PurchaseOrderStatus.PARTIALLY_RECEIVED)
                    .flatMap(po -> po.getItems().stream())
                    .filter(item -> item.getProduct().getId().equals(inventory.getProduct().getId()))
                    .mapToInt(item -> item.getQuantity() - item.getReceivedQuantity())
                    .sum();
            int maximum = inventory.getProduct().getMaximumStock() != null
                    ? inventory.getProduct().getMaximumStock() : 100;
            int suggested = Math.max(0, maximum - inventory.getQuantity() - outstanding);
            Map<String, Object> item = new HashMap<>();
            item.put("productId", inventory.getProduct().getId());
            item.put("productName", inventory.getProduct().getName());
            item.put("availableStock", inventory.getQuantity());
            item.put("outstandingOrderQuantity", outstanding);
            item.put("suggestedReorderQuantity", suggested);
            suggestions.add(item);
        }
        return suggestions;
    }

    public List<Map<String, Object>> getExpiryReport() {
        List<Map<String, Object>> result = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (Product product : productRepository.findAll()) {
            if (product.getExpiryDate() == null) continue;
            Map<String, Object> item = new HashMap<>();
            item.put("productId", product.getId());
            item.put("productName", product.getName());
            item.put("expiryDate", product.getExpiryDate());
            item.put("expired", !product.getExpiryDate().isAfter(today));
            item.put("nearExpiry", product.getExpiryDate().isAfter(today)
                    && product.getExpiryDate().isBefore(today.plusDays(30)));
            result.add(item);
        }
        return result;
    }
}
