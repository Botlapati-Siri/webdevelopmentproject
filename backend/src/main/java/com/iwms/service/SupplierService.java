package com.iwms.service;

import com.iwms.entity.Supplier;
import com.iwms.repository.SupplierRepository;
import com.iwms.repository.SupplierProductRepository;
import com.iwms.repository.ProductRepository;
import com.iwms.entity.SupplierProduct;
import com.iwms.entity.Product;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SupplierService {

    private final SupplierRepository supplierRepository;
    private final AuditLogService auditLogService;
    private final SupplierProductRepository supplierProductRepository;
    private final ProductRepository productRepository;

    public SupplierService(SupplierRepository supplierRepository, AuditLogService auditLogService,
                           SupplierProductRepository supplierProductRepository,
                           ProductRepository productRepository) {
        this.supplierRepository = supplierRepository;
        this.auditLogService = auditLogService;
        this.supplierProductRepository = supplierProductRepository;
        this.productRepository = productRepository;
    }

    public List<Supplier> getAllSuppliers() {
        return supplierRepository.findAll();
    }

    public Supplier getSupplierById(Long id) {
        return supplierRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Supplier not found"));
    }

    @Transactional
    public Supplier createSupplier(Supplier supplier) {
        Supplier saved = supplierRepository.save(supplier);
        auditLogService.log("SUPPLIER_CREATE", "Created supplier: " + saved.getName());
        return saved;
    }

    @Transactional
    public Supplier updateSupplier(Long id, Supplier supplierDetails) {
        Supplier supplier = getSupplierById(id);
        supplier.setName(supplierDetails.getName());
        supplier.setContactPerson(supplierDetails.getContactPerson());
        supplier.setEmail(supplierDetails.getEmail());
        supplier.setPhone(supplierDetails.getPhone());
        supplier.setAddress(supplierDetails.getAddress());
        if (supplierDetails.getActive() != null) supplier.setActive(supplierDetails.getActive());
        Supplier updated = supplierRepository.save(supplier);
        auditLogService.log("SUPPLIER_UPDATE", "Updated supplier details for ID: " + id);
        return updated;
    }

    @Transactional
    public void deleteSupplier(Long id) {
        Supplier s = getSupplierById(id);
        s.setActive(false);
        supplierRepository.save(s);
        auditLogService.log("SUPPLIER_DEACTIVATE", "Deactivated supplier: " + s.getName() + " (ID: " + id + ")");
    }

    public java.util.List<SupplierProduct> getSupplierProducts(Long supplierId) {
        getSupplierById(supplierId);
        return supplierProductRepository.findBySupplierIdAndActiveTrue(supplierId);
    }

    @Transactional
    public SupplierProduct assignProduct(Long supplierId, Long productId) {
        Supplier supplier = getSupplierById(supplierId);
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Product not found"));
        SupplierProduct mapping = supplierProductRepository
                .findBySupplierIdAndProductId(supplierId, productId)
                .orElseGet(() -> {
                    SupplierProduct newMapping = new SupplierProduct();
                    newMapping.setSupplier(supplier);
                    newMapping.setProduct(product);
                    newMapping.setActive(true);
                    return newMapping;
                });
        mapping.setActive(true);
        SupplierProduct saved = supplierProductRepository.save(mapping);
        auditLogService.log("SUPPLIER_PRODUCT_ASSIGN", "Assigned product " + product.getName()
                + " to supplier " + supplier.getName());
        return saved;
    }

    @Transactional
    public void removeProduct(Long supplierId, Long productId) {
        SupplierProduct mapping = supplierProductRepository
                .findBySupplierIdAndProductId(supplierId, productId)
                .orElseThrow(() -> new RuntimeException("Supplier-product mapping not found"));
        mapping.setActive(false);
        supplierProductRepository.save(mapping);
        auditLogService.log("SUPPLIER_PRODUCT_REMOVE", "Removed product mapping "
                + supplierId + "/" + productId);
    }
}
