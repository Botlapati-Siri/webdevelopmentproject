package com.iwms.controller;

import com.iwms.dto.InventoryAdjustmentRequest;
import com.iwms.entity.Inventory;
import com.iwms.entity.Product;
import com.iwms.entity.StockTransaction;
import com.iwms.dto.StockTransferRequest;
import com.iwms.entity.StockTransfer;
import com.iwms.service.TransferService;
import com.iwms.repository.StockTransactionRepository;
import com.iwms.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import org.springframework.security.core.context.SecurityContextHolder;
import com.iwms.entity.User;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryService inventoryService;
    private final StockTransactionRepository stockTransactionRepository;
    private final TransferService transferService;

    public InventoryController(InventoryService inventoryService, StockTransactionRepository stockTransactionRepository,
                               TransferService transferService) {
        this.inventoryService = inventoryService;
        this.stockTransactionRepository = stockTransactionRepository;
        this.transferService = transferService;
    }

    @GetMapping
    public ResponseEntity<List<Inventory>> getInventory(@RequestParam(required = false) Long warehouseId) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof User user
                && user.getWarehouse() != null
                && (user.getRole().name().equals("WAREHOUSE_MANAGER")
                || user.getRole().name().equals("WAREHOUSE_STAFF"))) {
            return ResponseEntity.ok(inventoryService.getInventoryByWarehouse(user.getWarehouse().getId()));
        }
        if (warehouseId != null) {
            return ResponseEntity.ok(inventoryService.getInventoryByWarehouse(warehouseId));
        }
        return ResponseEntity.ok(inventoryService.getAllInventory());
    }

    @PutMapping("/adjust")
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<Inventory> adjustInventory(@Valid @RequestBody InventoryAdjustmentRequest request) {
        Inventory adjusted = inventoryService.adjustInventory(request);
        return ResponseEntity.ok(adjusted);
    }

    @GetMapping("/low-stock")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<Inventory>> getLowStockItems() {
        return ResponseEntity.ok(inventoryService.getLowStockItems());
    }

    @PostMapping("/inward")
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<Inventory> inward(@Valid @RequestBody InventoryAdjustmentRequest request) {
        request.setType("ADD");
        return ResponseEntity.ok(inventoryService.adjustInventory(request));
    }

    @PostMapping("/outward")
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE_MANAGER', 'WAREHOUSE_STAFF')")
    public ResponseEntity<Inventory> outward(@Valid @RequestBody InventoryAdjustmentRequest request) {
        request.setType("SUBTRACT");
        return ResponseEntity.ok(inventoryService.adjustInventory(request));
    }

    @GetMapping("/transactions")
    public ResponseEntity<List<StockTransaction>> getTransactions() {
        return ResponseEntity.ok(stockTransactionRepository.findAllByOrderByCreatedAtDesc());
    }

    @PostMapping("/transfer")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StockTransfer> transfer(@Valid @RequestBody StockTransferRequest request) {
        return ResponseEntity.ok(transferService.requestTransfer(request));
    }

    // Product catalog operations
    @PostMapping("/products")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Product> createProduct(@Valid @RequestBody Product product) {
        Product created = inventoryService.createProduct(product);
        return ResponseEntity.ok(created);
    }

    @GetMapping("/products")
    public ResponseEntity<List<Product>> getAllProducts() {
        return ResponseEntity.ok(inventoryService.getAllProducts());
    }

    @GetMapping("/products/barcode/{barcode}")
    public ResponseEntity<Product> getProductByBarcode(@PathVariable String barcode) {
        Product product = inventoryService.getProductByBarcode(barcode);
        return ResponseEntity.ok(product);
    }

    @PutMapping("/products/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Product> updateProduct(@PathVariable Long id, @Valid @RequestBody Product product) {
        return ResponseEntity.ok(inventoryService.updateProduct(id, product));
    }

    @DeleteMapping("/products/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deactivateProduct(@PathVariable Long id) {
        inventoryService.deactivateProduct(id);
        return ResponseEntity.noContent().build();
    }
}
