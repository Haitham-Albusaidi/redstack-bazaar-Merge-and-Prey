package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.DTO.RoleUpdateRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.UserResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.VendorResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.VendorStatusUpdateRequest;
import com.redstack_bazaar.Merge_and_Prey.Service.AdminService;
import com.redstack_bazaar.Merge_and_Prey.security.AppUserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Admin-only endpoints for roles and vendor approval.
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

	private final AdminService adminService;

	// Injects the admin service
	public AdminController(AdminService adminService) {
		this.adminService = adminService;
	}

	// Changes a user's role
	@PatchMapping("/users/{id}/role")
	public ResponseEntity<UserResponse> changeRole(@PathVariable UUID id,
			@Valid @RequestBody RoleUpdateRequest request,
			@AuthenticationPrincipal AppUserPrincipal admin) {
		return ResponseEntity.ok(adminService.changeRole(admin.getId(), id, request.role()));
	}

	// Approves, blocks or resets a vendor shop
	@PatchMapping("/vendors/{id}/status")
	public ResponseEntity<VendorResponse> changeVendorStatus(@PathVariable UUID id,
			@Valid @RequestBody VendorStatusUpdateRequest request) {
		return ResponseEntity.ok(adminService.changeVendorStatus(id, request.status()));
	}
}
