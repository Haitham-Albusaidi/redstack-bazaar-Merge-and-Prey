package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.DTO.ProductRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.ProductResponse;
import com.redstack_bazaar.Merge_and_Prey.Service.CatalogService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final CatalogService catalogService;

    public ProductController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    /** Public product read. */
    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable UUID id) {
        return catalogService.get(id);
    }

    /** Creates a product and returns 201 with its Location header. */
    @PostMapping
    public ResponseEntity<ProductResponse> create(
            @Valid @RequestBody ProductRequest request,
            Authentication authentication) {
        ProductResponse created = catalogService.create(request, authentication);
        URI location = URI.create("/api/products/" + created.id());
        return ResponseEntity.created(location).body(created);
    }

    /** Updates a product and returns 200. */
    @PutMapping("/{id}")
    public ProductResponse update(
            @PathVariable UUID id,
            @Valid @RequestBody ProductRequest request,
            Authentication authentication) {
        return catalogService.update(id, request, authentication);
    }

    /** Deletes a product and returns 204. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            Authentication authentication) {
        catalogService.delete(id, authentication);
        return ResponseEntity.noContent().build();
    }
}
