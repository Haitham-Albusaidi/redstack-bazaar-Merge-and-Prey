package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.DTO.ScanCreateRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.ScanCreateResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.ScanHistoryResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.ScanUpdateRequest;
import com.redstack_bazaar.Merge_and_Prey.Service.InventoryScanService;
import com.redstack_bazaar.Merge_and_Prey.security.AppUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/inventory/scans")
public class InventoryScanController {

    private final InventoryScanService inventoryScanService;

    public InventoryScanController(InventoryScanService inventoryScanService) {
        this.inventoryScanService = inventoryScanService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    public ResponseEntity<ScanCreateResponse> createScan(
            @Valid @RequestBody ScanCreateRequest request,
            @AuthenticationPrincipal AppUserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        ScanCreateResponse response = inventoryScanService.createScan(
                request,
                principal.getId(),
                httpRequest.getRemoteAddr()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    public ResponseEntity<List<ScanHistoryResponse>> getScans() {
        return ResponseEntity.ok(inventoryScanService.getScans());
    }

    @GetMapping("/{scanId}")
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    public ResponseEntity<ScanHistoryResponse> getScan(@PathVariable UUID scanId) {
        return ResponseEntity.ok(inventoryScanService.getScan(scanId));
    }

    @PatchMapping("/{scanId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ScanHistoryResponse> updateScan(
            @PathVariable UUID scanId, @Valid @RequestBody ScanUpdateRequest request) {
        return ResponseEntity.ok(inventoryScanService.updateScan(scanId, request));
    }

    @DeleteMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteAllScans() {
        inventoryScanService.deleteAllScans();
        return ResponseEntity.noContent().build();
    }
}
