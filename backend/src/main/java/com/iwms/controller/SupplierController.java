package com.iwms.controller;

import com.iwms.entity.Supplier;
import com.iwms.service.SupplierService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.iwms.entity.SupplierProduct;
import com.iwms.entity.PurchaseOrder;
import com.iwms.repository.PurchaseOrderRepository;

@RestController
@RequestMapping("/api/suppliers")
public class SupplierController {

    private final SupplierService supplierService;
    private final PurchaseOrderRepository purchaseOrderRepository;

    public SupplierController(SupplierService supplierService, PurchaseOrderRepository purchaseOrderRepository) {
        this.supplierService = supplierService;
        this.purchaseOrderRepository = purchaseOrderRepository;
    }

    @GetMapping
    public ResponseEntity<List<Supplier>> getAllSuppliers() {
        return ResponseEntity.ok(supplierService.getAllSuppliers());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Supplier> getSupplierById(@PathVariable Long id) {
        return ResponseEntity.ok(supplierService.getSupplierById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Supplier> createSupplier(@Valid @RequestBody Supplier supplier) {
        Supplier created = supplierService.createSupplier(supplier);
        return ResponseEntity.ok(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Supplier> updateSupplier(@PathVariable Long id, @Valid @RequestBody Supplier supplier) {
        Supplier updated = supplierService.updateSupplier(id, supplier);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteSupplier(@PathVariable Long id) {
        supplierService.deleteSupplier(id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}/products")
    public ResponseEntity<List<SupplierProduct>> getSupplierProducts(@PathVariable Long id) {
        return ResponseEntity.ok(supplierService.getSupplierProducts(id));
    }

    @PostMapping("/{supplierId}/products/{productId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SupplierProduct> assignProduct(
            @PathVariable Long supplierId, @PathVariable Long productId) {
        return ResponseEntity.ok(supplierService.assignProduct(supplierId, productId));
    }

    @DeleteMapping("/{supplierId}/products/{productId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> removeProduct(
            @PathVariable Long supplierId, @PathVariable Long productId) {
        supplierService.removeProduct(supplierId, productId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/purchase-orders")
    public ResponseEntity<List<PurchaseOrder>> getPurchaseOrderHistory(@PathVariable Long id) {
        getSupplierById(id);
        return ResponseEntity.ok(purchaseOrderRepository.findBySupplierId(id));
    }
}
