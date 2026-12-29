package com.iwms.service;

import com.iwms.dto.InventoryAdjustmentRequest;
import com.iwms.dto.OrderItemRequest;
import com.iwms.dto.PurchaseOrderRequest;
import com.iwms.dto.PurchaseOrderReceiveRequest;
import com.iwms.dto.SalesOrderRequest;
import com.iwms.entity.*;
import com.iwms.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@Service
public class OrderService {

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SalesOrderRepository salesOrderRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final SupplierRepository supplierRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryService inventoryService;
    private final AuditLogService auditLogService;

    public OrderService(PurchaseOrderRepository purchaseOrderRepository, SalesOrderRepository salesOrderRepository,
                        ProductRepository productRepository, WarehouseRepository warehouseRepository,
                        SupplierRepository supplierRepository, InventoryRepository inventoryRepository,
                        InventoryService inventoryService, AuditLogService auditLogService) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.salesOrderRepository = salesOrderRepository;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.supplierRepository = supplierRepository;
        this.inventoryRepository = inventoryRepository;
        this.inventoryService = inventoryService;
        this.auditLogService = auditLogService;
    }

    // PURCHASE ORDERS
    @Transactional
    public PurchaseOrder createPurchaseOrder(PurchaseOrderRequest request) {
        Supplier supplier = supplierRepository.findById(request.getSupplierId())
                .orElseThrow(() -> new RuntimeException("Supplier not found"));

        Warehouse warehouse = warehouseRepository.findById(request.getWarehouseId())
                .orElseThrow(() -> new RuntimeException("Warehouse not found"));

        PurchaseOrder po = PurchaseOrder.builder()
                .supplier(supplier)
                .warehouse(warehouse)
                .status(PurchaseOrderStatus.PENDING)
                .totalAmount(BigDecimal.ZERO)
                .orderDate(LocalDateTime.now())
                .build();

        BigDecimal total = BigDecimal.ZERO;
        List<PurchaseOrderItem> items = new ArrayList<>();

        for (OrderItemRequest itemReq : request.getItems()) {
            Product product = productRepository.findById(itemReq.getProductId())
                    .orElseThrow(() -> new RuntimeException("Product not found: " + itemReq.getProductId()));

            BigDecimal itemPrice = itemReq.getPrice() != null ? itemReq.getPrice() : product.getPrice();
            BigDecimal itemTotal = itemPrice.multiply(BigDecimal.valueOf(itemReq.getQuantity()));
            total = total.add(itemTotal);

            PurchaseOrderItem item = PurchaseOrderItem.builder()
                    .purchaseOrder(po)
                    .product(product)
                    .quantity(itemReq.getQuantity())
                    .price(itemPrice)
                    .build();

            items.add(item);
        }

        po.setTotalAmount(total);
        po.setItems(items);

        PurchaseOrder savedPo = purchaseOrderRepository.save(po);
        auditLogService.log("PO_CREATE", "Created Purchase Order ID: " + savedPo.getId() + " for supplier: " + supplier.getName());
        return savedPo;
    }

    @Transactional
    public PurchaseOrder updatePurchaseOrderStatus(Long poId, PurchaseOrderStatus status) {
        PurchaseOrder po = purchaseOrderRepository.findById(poId)
                .orElseThrow(() -> new RuntimeException("Purchase Order not found"));

        if (po.getStatus() == PurchaseOrderStatus.RECEIVED || po.getStatus() == PurchaseOrderStatus.CANCELLED) {
            throw new RuntimeException("Cannot change status of a completed/cancelled order");
        }
        if (status == PurchaseOrderStatus.REJECTED && po.getStatus() == PurchaseOrderStatus.APPROVED) {
            throw new RuntimeException("Approved purchase orders cannot be rejected");
        }
        if ((status == PurchaseOrderStatus.APPROVED || status == PurchaseOrderStatus.REJECTED)
                && !hasRole("ROLE_ADMIN")) {
            throw new RuntimeException("Only administrators can approve or reject purchase orders");
        }
        po.setStatus(status);
        PurchaseOrder updatedPo = purchaseOrderRepository.save(po);
        auditLogService.log("PO_STATUS", "Updated Purchase Order ID " + poId + " status to: " + status);
        return updatedPo;
    }

    @Transactional
    public PurchaseOrder receivePurchaseOrder(Long poId) {
        return receivePurchaseOrder(poId, null);
    }

    @Transactional
    public PurchaseOrder receivePurchaseOrder(Long poId, PurchaseOrderReceiveRequest request) {
        PurchaseOrder po = purchaseOrderRepository.findById(poId)
                .orElseThrow(() -> new RuntimeException("Purchase Order not found"));
        if (po.getStatus() == PurchaseOrderStatus.RECEIVED) {
            throw new RuntimeException("Purchase order has already been fully received");
        }
        if (po.getStatus() != PurchaseOrderStatus.APPROVED
                && po.getStatus() != PurchaseOrderStatus.ORDERED
                && po.getStatus() != PurchaseOrderStatus.PARTIALLY_RECEIVED) {
            throw new RuntimeException("Only approved or ordered purchase orders can be received");
        }
        java.util.Map<Long, Integer> requestedQuantities = new java.util.HashMap<>();
        if (request != null && request.getItems() != null) {
            for (OrderItemRequest item : request.getItems()) {
                if (item.getQuantity() == null || item.getQuantity() < 1) {
                    throw new RuntimeException("Received quantity must be at least 1");
                }
                requestedQuantities.merge(item.getProductId(), item.getQuantity(), Integer::sum);
            }
        }
        for (PurchaseOrderItem item : po.getItems()) {
            int remaining = item.getQuantity() - item.getReceivedQuantity();
            int receiveQuantity = requestedQuantities.isEmpty()
                    ? remaining
                    : requestedQuantities.getOrDefault(item.getProduct().getId(), 0);
            if (receiveQuantity > remaining) {
                throw new RuntimeException("Receive quantity exceeds remaining quantity for "
                        + item.getProduct().getName());
            }
            if (receiveQuantity <= 0) continue;
            InventoryAdjustmentRequest adj = new InventoryAdjustmentRequest();
            adj.setProductId(item.getProduct().getId());
            adj.setWarehouseId(po.getWarehouse().getId());
            adj.setQuantity(receiveQuantity);
            adj.setType("ADD");
            adj.setReason("Purchase order receipt " + po.getPoNumber());
            adj.setIdempotencyKey("PO-" + po.getId() + "-ITEM-" + item.getId()
                    + "-RECEIVED-" + (item.getReceivedQuantity() + receiveQuantity));
            inventoryService.adjustInventory(adj);
            item.setReceivedQuantity(item.getReceivedQuantity() + receiveQuantity);
        }
        boolean fullyReceived = po.getItems().stream()
                .allMatch(item -> item.getReceivedQuantity() >= item.getQuantity());
        po.setStatus(fullyReceived ? PurchaseOrderStatus.RECEIVED : PurchaseOrderStatus.PARTIALLY_RECEIVED);
        if (fullyReceived) po.setReceivedAt(LocalDateTime.now());
        PurchaseOrder saved = purchaseOrderRepository.save(po);
        auditLogService.log("PO_FULFILL", "Stock received for Purchase Order " + po.getPoNumber()
                + " with status " + po.getStatus());
        return saved;
    }

    private boolean hasRole(String role) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> role.equals(authority.getAuthority()));
    }

    public List<PurchaseOrder> getAllPurchaseOrders() {
        return purchaseOrderRepository.findAll();
    }

    // SALES ORDERS
    @Transactional
    public SalesOrder createSalesOrder(SalesOrderRequest request) {
        Warehouse warehouse = warehouseRepository.findById(request.getWarehouseId())
                .orElseThrow(() -> new RuntimeException("Warehouse not found"));

        SalesOrder so = SalesOrder.builder()
                .customerName(request.getCustomerName())
                .warehouse(warehouse)
                .status(SalesOrderStatus.PENDING)
                .totalAmount(BigDecimal.ZERO)
                .orderDate(LocalDateTime.now())
                .build();

        BigDecimal total = BigDecimal.ZERO;
        List<SalesOrderItem> items = new ArrayList<>();

        for (OrderItemRequest itemReq : request.getItems()) {
            Product product = productRepository.findById(itemReq.getProductId())
                    .orElseThrow(() -> new RuntimeException("Product not found: " + itemReq.getProductId()));

            BigDecimal itemPrice = itemReq.getPrice() != null ? itemReq.getPrice() : product.getPrice();
            BigDecimal itemTotal = itemPrice.multiply(BigDecimal.valueOf(itemReq.getQuantity()));
            total = total.add(itemTotal);

            SalesOrderItem item = SalesOrderItem.builder()
                    .salesOrder(so)
                    .product(product)
                    .quantity(itemReq.getQuantity())
                    .price(itemPrice)
                    .build();

            items.add(item);
        }

        so.setTotalAmount(total);
        so.setItems(items);

        SalesOrder savedSo = salesOrderRepository.save(so);
        auditLogService.log("SO_CREATE", "Created Sales Order ID: " + savedSo.getId() + " for customer: " + request.getCustomerName());
        return savedSo;
    }

    @Transactional
    public SalesOrder updateSalesOrderStatus(Long soId, SalesOrderStatus status) {
        SalesOrder so = salesOrderRepository.findById(soId)
                .orElseThrow(() -> new RuntimeException("Sales Order not found"));

        if (so.getStatus() == SalesOrderStatus.DELIVERED || so.getStatus() == SalesOrderStatus.CANCELLED) {
            throw new RuntimeException("Cannot change status of a completed/cancelled order");
        }

        // If status changes to DISPATCHED, subtract items from warehouse inventory
        if (status == SalesOrderStatus.DISPATCHED) {
            // First check if all items are in stock
            for (SalesOrderItem item : so.getItems()) {
                Inventory inv = inventoryRepository.findByProductIdAndWarehouseId(
                        item.getProduct().getId(), so.getWarehouse().getId())
                        .orElseThrow(() -> new RuntimeException("No inventory found for Product: " + item.getProduct().getName() + " in Warehouse: " + so.getWarehouse().getName()));
                
                if (inv.getQuantity() < item.getQuantity()) {
                    throw new RuntimeException("Insufficient stock for Product: " + item.getProduct().getName() + ". Available: " + inv.getQuantity() + ", Ordered: " + item.getQuantity());
                }
            }

            // Perform subtraction
            for (SalesOrderItem item : so.getItems()) {
                InventoryAdjustmentRequest adj = new InventoryAdjustmentRequest();
                adj.setProductId(item.getProduct().getId());
                adj.setWarehouseId(so.getWarehouse().getId());
                adj.setQuantity(item.getQuantity());
                adj.setType("SUBTRACT");
                inventoryService.adjustInventory(adj);
            }
            auditLogService.log("SO_DISPATCH", "Stock dispatched for Sales Order ID: " + soId);
        }

        so.setStatus(status);
        SalesOrder updatedSo = salesOrderRepository.save(so);
        auditLogService.log("SO_STATUS", "Updated Sales Order ID " + soId + " status to: " + status);
        return updatedSo;
    }

    public List<SalesOrder> getAllSalesOrders() {
        return salesOrderRepository.findAll();
    }
}
