package com.iwms.controller;

import com.iwms.service.ReportService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import com.lowagie.text.Document;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import java.io.ByteArrayOutputStream;

@RestController
@RequestMapping("/api/reports")
@PreAuthorize("hasRole('ADMIN')")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<Map<String, Object>> getDashboardStats() {
        return ResponseEntity.ok(reportService.getDashboardStats());
    }

    @GetMapping("/export/csv")
    public ResponseEntity<byte[]> exportCsv() {
        Map<String, Object> stats = reportService.getDashboardStats();
        String csv = "Metric,Value\n"
                + "Total Products," + stats.get("totalProducts") + "\n"
                + "Total Warehouses," + stats.get("totalWarehouses") + "\n"
                + "Total Stock Quantity," + stats.get("totalStockQuantity") + "\n"
                + "Low Stock Items," + stats.get("lowStockCount") + "\n";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=inventory-report.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @GetMapping("/export/excel")
    public ResponseEntity<byte[]> exportExcel() {
        Map<String, Object> stats = reportService.getDashboardStats();
        String csv = "Metric\tValue\n"
                + "Total Products\t" + stats.get("totalProducts") + "\n"
                + "Total Warehouses\t" + stats.get("totalWarehouses") + "\n"
                + "Total Stock Quantity\t" + stats.get("totalStockQuantity") + "\n"
                + "Low Stock Items\t" + stats.get("lowStockCount") + "\n";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=inventory-report.xls")
                .contentType(MediaType.parseMediaType("application/vnd.ms-excel"))
                .body(csv.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @GetMapping("/export/pdf")
    public ResponseEntity<byte[]> exportPdf() {
        Map<String, Object> stats = reportService.getDashboardStats();
        try {
            ByteArrayOutputStream stream = new ByteArrayOutputStream();
            Document document = new Document();
            PdfWriter.getInstance(document, stream);
            document.open();
            document.add(new Paragraph("IWMS Inventory Report"));
            document.add(new Paragraph("Total Products: " + stats.get("totalProducts")));
            document.add(new Paragraph("Total Warehouses: " + stats.get("totalWarehouses")));
            document.add(new Paragraph("Total Stock Quantity: " + stats.get("totalStockQuantity")));
            document.add(new Paragraph("Low Stock Items: " + stats.get("lowStockCount")));
            document.close();
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=inventory-report.pdf")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(stream.toByteArray());
        } catch (Exception exception) {
            throw new RuntimeException("Unable to generate PDF report", exception);
        }
    }

}
