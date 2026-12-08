package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.DTO.CategoryRevenueResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.LowStockProductResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.TopProductResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.VendorRevenueResponse;
import com.redstack_bazaar.Merge_and_Prey.Service.AdminReportService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Exposes admin-only sales and stock report endpoints.
 */
@RestController
@RequestMapping("/api/admin/reports")
public class AdminReportController {

	private final AdminReportService adminReportService;

	// Injects the admin report service
	public AdminReportController(AdminReportService adminReportService) {
		this.adminReportService = adminReportService;
	}

	// Returns the top five products by units sold
	@GetMapping("/top-products")
	public ResponseEntity<List<TopProductResponse>> getTopProducts() {
		return ResponseEntity.ok(adminReportService.getTopProducts());
	}

	// Returns merchandise revenue grouped by vendor
	@GetMapping("/revenue-by-vendor")
	public ResponseEntity<List<VendorRevenueResponse>> getRevenueByVendor() {
		return ResponseEntity.ok(adminReportService.getRevenueByVendor());
	}

	// Returns merchandise revenue grouped by product category
	@GetMapping("/revenue-by-category")
	public ResponseEntity<List<CategoryRevenueResponse>> getRevenueByCategory() {
		return ResponseEntity.ok(adminReportService.getRevenueByCategory());
	}

	// Returns products with stock below five
	@GetMapping("/low-stock")
	public ResponseEntity<List<LowStockProductResponse>> getLowStockProducts() {
		return ResponseEntity.ok(adminReportService.getLowStockProducts());
	}
}
