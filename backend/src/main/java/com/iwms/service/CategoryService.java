package com.iwms.service;

import com.iwms.entity.Category;
import com.iwms.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class CategoryService {
    private final CategoryRepository categoryRepository;
    private final AuditLogService auditLogService;

    public CategoryService(CategoryRepository categoryRepository, AuditLogService auditLogService) {
        this.categoryRepository = categoryRepository;
        this.auditLogService = auditLogService;
    }

    public List<Category> getAll() {
        return categoryRepository.findAll();
    }

    @Transactional
    public Category create(Category category) {
        Category saved = categoryRepository.save(category);
        auditLogService.log("CATEGORY_CREATE", "Created category: " + saved.getName());
        return saved;
    }

    @Transactional
    public Category update(Long id, Category details) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Category not found"));
        category.setName(details.getName());
        category.setDescription(details.getDescription());
        category.setActive(details.getActive());
        Category saved = categoryRepository.save(category);
        auditLogService.log("CATEGORY_UPDATE", "Updated category: " + saved.getName());
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Category not found"));
        categoryRepository.delete(category);
        auditLogService.log("CATEGORY_DELETE", "Deleted category: " + category.getName());
    }
}
