package com.iwms;

import com.iwms.dto.OrderItemRequest;
import com.iwms.dto.PurchaseOrderRequest;
import com.iwms.entity.*;
import com.iwms.repository.*;
import com.iwms.service.OrderService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("local")
class P101WorkflowTest {

    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private SupplierRepository supplierRepository;
    @Autowired
    private WarehouseRepository warehouseRepository;
    @Autowired
    private InventoryRepository inventoryRepository;
    @Autowired
    private NotificationRepository notificationRepository;
    @Autowired
    private OrderService orderService;

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void wirelessMouseLowStockPurchaseAndReceiptReaches100() {
        Product mouse = productRepository.findBySku("P101").orElseThrow();
        Supplier supplier = supplierRepository.findAll().stream().findFirst().orElseThrow();
        Warehouse warehouse = warehouseRepository.findAll().stream()
                .filter(item -> "Main Warehouse".equals(item.getName()))
                .findFirst()
                .orElseThrow();
        Inventory inventory = inventoryRepository.findByProductIdAndWarehouseId(mouse.getId(), warehouse.getId())
                .orElseThrow();

        assertEquals(10, inventory.getQuantity());
        assertEquals(10, mouse.getMinimumStock());
        assertEquals(100, mouse.getMaximumStock());
        assertTrue(notificationRepository.findAll().stream()
                .anyMatch(item -> item.getProductId().equals(mouse.getId()) && !item.getResolved()));

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        "admin",
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        SecurityContextHolder.getContext().setAuthentication(authentication);

        PurchaseOrderRequest request = new PurchaseOrderRequest();
        request.setSupplierId(supplier.getId());
        request.setWarehouseId(warehouse.getId());
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(mouse.getId());
        item.setQuantity(90);
        request.setItems(List.of(item));

        PurchaseOrder purchaseOrder = orderService.createPurchaseOrder(request);
        assertEquals(PurchaseOrderStatus.PENDING, purchaseOrder.getStatus());

        PurchaseOrder approved = orderService.updatePurchaseOrderStatus(
                purchaseOrder.getId(), PurchaseOrderStatus.APPROVED);
        assertEquals(PurchaseOrderStatus.APPROVED, approved.getStatus());

        PurchaseOrder received = orderService.receivePurchaseOrder(purchaseOrder.getId());
        assertEquals(PurchaseOrderStatus.RECEIVED, received.getStatus());

        Inventory replenished = inventoryRepository
                .findByProductIdAndWarehouseId(mouse.getId(), warehouse.getId())
                .orElseThrow();
        assertEquals(100, replenished.getQuantity());
        assertTrue(notificationRepository.findAll().stream()
                .anyMatch(itemRecord -> itemRecord.getProductId().equals(mouse.getId()) && itemRecord.getResolved()));
    }
}
