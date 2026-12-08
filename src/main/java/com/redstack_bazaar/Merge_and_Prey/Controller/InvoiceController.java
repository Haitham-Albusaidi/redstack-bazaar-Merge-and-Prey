package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.DTO.GenerateInvoiceRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.InvoiceResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.Invoice;
import com.redstack_bazaar.Merge_and_Prey.Service.InvoiceFileService;
import com.redstack_bazaar.Merge_and_Prey.Service.InvoiceNotFoundException;
import com.redstack_bazaar.Merge_and_Prey.Service.InvoiceService;
import jakarta.validation.Valid;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
	private final InvoiceFileService invoiceFileService;

	// Injects invoice authorization and file resolution services
	public InvoiceController(InvoiceService invoiceService, InvoiceFileService invoiceFileService) {
		this.invoiceService = invoiceService;
		this.invoiceFileService = invoiceFileService;
	}

	// Generates an invoice from a validated request DTO and returns its metadata
	@PostMapping
	public ResponseEntity<InvoiceResponse> generateInvoice(@Valid @RequestBody GenerateInvoiceRequest request) {
		InvoiceResponse response = invoiceService.generateInvoice(request);
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	// Downloads an invoice text file after verifying customer ownership or admin role
	@GetMapping("/{id}/download")
	public ResponseEntity<Resource> downloadInvoice(@PathVariable UUID id, Authentication authentication) {
		boolean isAdmin = hasAdminRole(authentication);
		UUID requesterId = extractCustomerId(authentication);

		Invoice invoice = invoiceService.getAuthorizedInvoice(id, requesterId, isAdmin);
		Path resolvedPath = invoiceFileService.resolveSafePath(invoice.getFilePath());

		if (!Files.exists(resolvedPath) || !Files.isRegularFile(resolvedPath)) {
			return ResponseEntity.notFound().build();
		}

		String downloadFilename = invoice.getInvoiceNumber() + ".txt";
		ContentDisposition disposition = ContentDisposition.attachment()
				.filename(downloadFilename, StandardCharsets.UTF_8)
				.build();

		return ResponseEntity.ok()
				.contentType(TEXT_PLAIN_UTF8)
				.header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
				.body(new FileSystemResource(resolvedPath));
	}

	// Returns 404 when the requested invoice does not exist
	@ExceptionHandler(InvoiceNotFoundException.class)
	public ResponseEntity<Void> handleNotFound() {
		return ResponseEntity.notFound().build();
	}

	// Returns 403 when a customer attempts to download another customer's invoice
	@ExceptionHandler(AccessDeniedException.class)
	public ResponseEntity<Void> handleForbidden() {
		return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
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
