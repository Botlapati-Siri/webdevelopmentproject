package com.iwms.controller;

import com.iwms.dto.PurchaseOrderRequest;
import com.iwms.dto.PurchaseOrderReceiveRequest;
import com.iwms.entity.PurchaseOrder;
import com.iwms.entity.PurchaseOrderStatus;
import com.iwms.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/purchase-orders")
public class PurchaseOrderController {
    private final OrderService orderService;

    public PurchaseOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public ResponseEntity<List<PurchaseOrder>> getAll() {
        return ResponseEntity.ok(orderService.getAllPurchaseOrders());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PurchaseOrder> create(@Valid @RequestBody PurchaseOrderRequest request) {
        return ResponseEntity.ok(orderService.createPurchaseOrder(request));
    }

    @PutMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PurchaseOrder> approve(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.updatePurchaseOrderStatus(id, PurchaseOrderStatus.APPROVED));
    }

    @PutMapping("/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PurchaseOrder> reject(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.updatePurchaseOrderStatus(id, PurchaseOrderStatus.REJECTED));
    }

    @PostMapping("/{id}/receive")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PurchaseOrder> receive(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.receivePurchaseOrder(id));
    }

    @PostMapping("/{id}/receive-items")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PurchaseOrder> receiveItems(
            @PathVariable Long id, @Valid @RequestBody PurchaseOrderReceiveRequest request) {
        return ResponseEntity.ok(orderService.receivePurchaseOrder(id, request));
    }
}
