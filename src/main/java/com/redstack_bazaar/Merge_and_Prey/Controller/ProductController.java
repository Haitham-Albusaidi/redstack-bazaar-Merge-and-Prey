package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.DTO.ProductRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.ProductResponse;
import com.redstack_bazaar.Merge_and_Prey.Service.CatalogService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import com.redstack_bazaar.Merge_and_Prey.DTO.ProductPageResponse;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    @Autowired
    private CatalogService catalogService;

    @GetMapping
    public ProductPageResponse search(
            @RequestParam(name = "category", required = false) Category category,
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "minPrice", required = false) BigDecimal minPrice,
            @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice,
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "size", required = false) Integer size,
            @RequestParam(name = "sort", required = false) String sort
    ) {
        return catalogService.searchPublicProducts(
                category,
                q,
                minPrice,
                maxPrice,
                page,
                size,
                sort
        );
    }
    /** Public product read. */
    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable UUID id, @RequestParam(required = false) String currency) {
        return catalogService.get(id, currency);
    }

    @GetMapping("/mine")
    public List<ProductResponse> getVendorProducts(Authentication authentication) {
        return catalogService.getVendorProducts(authentication);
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
