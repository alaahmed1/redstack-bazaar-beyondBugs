package com.redstack.bazaar.controller;

import com.redstack.bazaar.dto.CategoryRevenueResponse;
import com.redstack.bazaar.dto.LowStockProductResponse;
import com.redstack.bazaar.dto.TopProductResponse;
import com.redstack.bazaar.dto.VendorRevenueResponse;
import com.redstack.bazaar.service.AdminReportService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Admin-only sales and stock reports (F14). */
@RestController
@RequestMapping("/api/admin/reports")
@PreAuthorize("hasRole('ADMIN')")
public class AdminReportController {

    private final AdminReportService reportService;

    public AdminReportController(AdminReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/top-products")
    public List<TopProductResponse> topProducts() {
        return reportService.topProducts();
    }

    @GetMapping("/revenue/vendors")
    public List<VendorRevenueResponse> revenueByVendor() {
        return reportService.revenueByVendor();
    }

    @GetMapping("/revenue/categories")
    public List<CategoryRevenueResponse> revenueByCategory() {
        return reportService.revenueByCategory();
    }

    @GetMapping("/low-stock")
    public List<LowStockProductResponse> lowStock() {
        return reportService.lowStock();
    }
}
