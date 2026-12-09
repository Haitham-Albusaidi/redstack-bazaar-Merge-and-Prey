package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceResponse;
import com.redstack_bazaar.Merge_and_Prey.Service.InvoiceService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Exposes endpoints for authorized customers and admins to download invoice files.
 */
@RestController
@RequestMapping("/api/invoices")
public class InvoiceController {

	private static final MediaType TEXT_PLAIN_UTF8 = new MediaType("text", "plain", StandardCharsets.UTF_8);

	private final InvoiceService invoiceService;

	// Injects the invoice service
	public InvoiceController(InvoiceService invoiceService) {
		this.invoiceService = invoiceService;
	}

	// Downloads an invoice text file after verifying customer ownership or admin role
	@GetMapping("/{id}/download")
	@PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
	public ResponseEntity<Resource> downloadInvoice(@PathVariable UUID id, Authentication authentication) {
		boolean isAdmin = hasAdminRole(authentication);
		UUID requesterId = extractCustomerId(authentication);

		InvoiceResponse invoice = invoiceService.getAuthorizedInvoice(id, requesterId, isAdmin);
		Path resolvedPath = invoiceService.resolveSafePath(invoice.filePath());

		if (!Files.exists(resolvedPath) || !Files.isRegularFile(resolvedPath)) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice file not found");
		}

		String downloadFilename = invoice.invoiceNumber() + ".txt";
		ContentDisposition disposition = ContentDisposition.attachment()
				.filename(downloadFilename, StandardCharsets.UTF_8)
				.build();

		return ResponseEntity.ok()
				.contentType(TEXT_PLAIN_UTF8)
				.header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
				.body(new FileSystemResource(resolvedPath));
	}

	// Checks whether the authenticated user holds ROLE_ADMIN
	private boolean hasAdminRole(Authentication authentication) {
		if (authentication == null) {
			return false;
		}
		for (GrantedAuthority authority : authentication.getAuthorities()) {
			if ("ROLE_ADMIN".equals(authority.getAuthority())) {
				return true;
			}
		}
		return false;
	}

	// Extracts the authenticated customer UUID from the principal name
	private UUID extractCustomerId(Authentication authentication) {
		if (authentication == null || authentication.getName() == null) {
			return null;
		}
		try {
			return UUID.fromString(authentication.getName());
		} catch (IllegalArgumentException ex) {
			return null;
		}
	}
}
