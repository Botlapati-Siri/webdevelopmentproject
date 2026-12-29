package com.iwms.controller;

import com.iwms.service.ReportService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/analytics")
@PreAuthorize("hasRole('ADMIN')")
public class AnalyticsController {
    private final ReportService reportService;

    public AnalyticsController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<Map<String, Object>> dashboard() {
        return ResponseEntity.ok(reportService.getDashboardStats());
    }

    @GetMapping("/stock-movement")
    public ResponseEntity<Map<String, Object>> stockMovement() {
        return ResponseEntity.ok(reportService.getStockMovement());
    }

    @GetMapping("/warehouse-stock")
    public ResponseEntity<Map<String, Object>> warehouseStock() {
        return ResponseEntity.ok(reportService.getDashboardStats());
    }

    @GetMapping("/stock-prediction")
    public ResponseEntity<Map<String, Object>> stockPrediction() {
        return ResponseEntity.ok(reportService.getStockPrediction());
    }

    @GetMapping("/reorder-suggestions")
    public ResponseEntity<List<Map<String, Object>>> reorderSuggestions() {
        return ResponseEntity.ok(reportService.getReorderSuggestions());
    }

    @GetMapping("/expiry")
    public ResponseEntity<List<Map<String, Object>>> expiry() {
        return ResponseEntity.ok(reportService.getExpiryReport());
    }

    @GetMapping("/reports")
    public ResponseEntity<Map<String, Object>> reports() {
        return ResponseEntity.ok(reportService.getDashboardStats());
    }
}
