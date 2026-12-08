package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.ProductRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.ProductResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.Product;
import com.redstack_bazaar.Merge_and_Prey.Entities.VendorProfile;
import com.redstack_bazaar.Merge_and_Prey.category.CategoryRuleRegistry;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;
import com.redstack_bazaar.Merge_and_Prey.repository.AppUserRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.ProductRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.VendorProfileRepository;
import com.redstack_bazaar.Merge_and_Prey.security.AppUserPrincipal;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
@Transactional
public class CatalogService {
    private final ProductRepository products;
    private final VendorProfileRepository vendors;
    private final AppUserRepository users;
    private final CategoryRuleRegistry categoryRules;

    public CatalogService(
            ProductRepository products,
            VendorProfileRepository vendors,
            AppUserRepository users,
            CategoryRuleRegistry categoryRules) {
        this.products = products;
        this.vendors = vendors;
        this.users = users;
        this.categoryRules = categoryRules;
    }

    /** Public read: returns 404 if the product does not exist. */
    @Transactional(readOnly = true)
    public ProductResponse get(UUID id) {
        return toResponse(findProduct(id));
    }

    /** Creates a product for the authenticated vendor or for an admin-selected seller. */
    public ProductResponse create(ProductRequest request, Authentication authentication) {
        AppUser actor = currentUser(authentication);
        VendorProfile seller;

        if (actor.getRole() == Role.ADMIN) {
            if (request.sellerId() == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "sellerId is required for admin creates");
            }
            seller = vendors.findById(request.sellerId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST, "Seller not found"));
        } else if (actor.getRole() == Role.VENDOR) {
            if (request.sellerId() != null) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Vendors cannot choose a seller");
            }
            seller = vendors.findByUser_Id(actor.getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
            requireApproved(seller);
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        Product product = new Product(
                request.name(), request.price(), request.stock(), request.category(), seller);
        copyDetails(request, product);

        categoryRules.getRule(product.getCategory()).validate(product);

        return toResponse(products.save(product));
    }

    /** Updates an existing product; only its vendor or an admin may do so. */
    public ProductResponse update(
            UUID id, ProductRequest request, Authentication authentication) {
        Product product = findProduct(id);
        authorizeWrite(product, authentication);

        if (request.sellerId() != null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "sellerId cannot be changed on update");
        }

        product.setName(request.name());
        product.setPrice(request.price());
        product.setStock(request.stock());
        product.setCategory(request.category());
        copyDetails(request, product);

        categoryRules.getRule(product.getCategory()).validate(product);

        return toResponse(products.save(product));
    }

    /** Deletes an existing product after checking its owner. */
    public void delete(UUID id, Authentication authentication) {
        Product product = findProduct(id);
        authorizeWrite(product, authentication);

        try {
            products.delete(product);
            products.flush();
        } catch (DataIntegrityViolationException exception) {
            // Order or scan history references the product; keep that history readable.
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Product is referenced by existing records");
        }
    }

    private Product findProduct(UUID id) {
        return products.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private AppUser currentUser(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof AppUserPrincipal principal)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        return users.findById(principal.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private void authorizeWrite(Product product, Authentication authentication) {
        AppUser actor = currentUser(authentication);

        if (actor.getRole() == Role.ADMIN) {
            return; // Admin may manage any product.
        }

        if (actor.getRole() != Role.VENDOR || !product.getVendor().getUser().getId().equals(actor.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        // Vendors may update or delete products only while their profile is approved.
        requireApproved(product.getVendor());
    }

    private void requireApproved(VendorProfile vendor) {
        if (vendor.getStatus() != VendorStatus.APPROVED) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Vendor is not approved to sell");
        }
    }

    private void copyDetails(ProductRequest request, Product product) {
        product.setDescription(request.description());
        product.setSize(request.size());
        product.setWarrantyMonths(request.warrantyMonths());
        product.setMaterial(request.material());
        product.setMinAge(request.minAge());
    }

    private ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getStock(),
                product.getCategory(),
                product.getSize(),
                product.getWarrantyMonths(),
                product.getMaterial(),
                product.getMinAge(),
                product.getVendor().getId()
        );
    }
}
