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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.redstack_bazaar.Merge_and_Prey.DTO.ProductPageResponse;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.RoundingMode;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class CatalogService {
    private static final int DEFAULT_PAGE = 0;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> PUBLIC_SORT_FIELDS = Set.of("price", "name");

    @Autowired
    private ProductRepository products;

    @Autowired
    private VendorProfileRepository vendors;

    @Autowired
    private AppUserRepository users;

    @Autowired
    private CategoryRuleRegistry categoryRules;

    private static final Logger log = LoggerFactory.getLogger(CatalogService.class);
    private static final Set<String> SUPPORTED_CURRENCIES = Set.of("OMR", "USD", "EUR", "GBP");

    @Autowired
    private ExchangeRateClient exchangeRateClient;

    /** Public read: returns 404 if the product does not exist. */
    @Transactional(readOnly = true)
    public ProductResponse get(UUID id) {
        return toResponse(findProduct(id));
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getVendorProducts(Authentication authentication) {
        AppUser vendor = currentUser(authentication);
        if (vendor.getRole() != Role.VENDOR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return products.findAllByVendor_User_IdOrderByNameAscIdAsc(vendor.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductPageResponse searchPublicProducts(
            Category category,
            String q,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Integer requestedPage,
            Integer requestedSize,
            String requestedSort
    ) {
        if (minPrice != null && minPrice.signum() < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "minPrice must be nonnegative"
            );
        }

        if (maxPrice != null && maxPrice.signum() < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "maxPrice must be nonnegative"
            );
        }

        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "minPrice must be less than or equal to maxPrice"
            );
        }

        int page = requestedPage == null ? DEFAULT_PAGE : requestedPage;
        int size = requestedSize == null ? DEFAULT_PAGE_SIZE : requestedSize;

        if (page < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "page must be zero or greater"
            );
        }

        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "size must be between 1 and " + MAX_PAGE_SIZE
            );
        }

        Sort sort = parsePublicSort(requestedSort);
        Pageable pageable = PageRequest.of(page, size, sort);

        String normalizedQuery = q == null ? null : q.trim().toLowerCase(Locale.ROOT);
        if (normalizedQuery != null && normalizedQuery.isEmpty()) {
            normalizedQuery = null;
        }

        String pattern = normalizedQuery == null
                ? null
                : "%" + normalizedQuery + "%";

        Page<ProductResponse> results = products.searchPublicProducts(
                        category,
                        normalizedQuery,
                        pattern,
                        minPrice,
                        maxPrice,
                        pageable
                )
                .map(this::toResponse);

        return ProductPageResponse.from(results);
    }

    /** Updates an existing product; only its vendor or an admin may do so. */
    public ProductResponse update(UUID id, ProductRequest request, Authentication authentication) {
        Product product = findProduct(id);
        authorizeWrite(product, authentication);

        if (request.sellerId() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "sellerId cannot be changed on update");
        }

        product.setName(request.name());
        product.setPrice(request.price());
        product.setStock(request.stock());
        product.setCategory(request.category());
        copyDetails(request, product);

        categoryRules.getRule(product.getCategory()).validate(product);

        return toResponse(products.save(product));
    }

    private Sort parsePublicSort(String requestedSort) {
        if (requestedSort == null || requestedSort.isBlank()) {
            return Sort.by(Sort.Order.asc("price"), Sort.Order.asc("id"));
        }

        String[] parts = requestedSort.split(",", -1);
        if (parts.length > 2) {
            throw invalidSort();
        }

        String field = parts[0].trim();
        if (!PUBLIC_SORT_FIELDS.contains(field)) {
            throw invalidSort();
        }

        Sort.Direction direction;
        try {
            direction = parts.length == 1 || parts[1].isBlank() ? Sort.Direction.ASC : Sort.Direction.fromString(parts[1].trim());
        } catch (IllegalArgumentException exception) {
            throw invalidSort();
        }

        return Sort.by(new Sort.Order(direction, field), new Sort.Order(direction, "id"));
    }

    private ResponseStatusException invalidSort() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "sort must use an allowed field (price or name) and direction (asc or desc)");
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
    @Transactional(readOnly = true)
    public ProductResponse get(UUID id, String requestedCurrency) {
        Product product = findProduct(id);

        String currency = requestedCurrency == null ? "OMR" : requestedCurrency.trim().toUpperCase(Locale.ROOT);

        if (!SUPPORTED_CURRENCIES.contains(currency)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported currency: " + currency);
        }

        BigDecimal originalPrice = product.getPrice();

        if ("OMR".equals(currency)) {
            return toResponse(product, originalPrice, "OMR");
        }

        try {
            BigDecimal rate = exchangeRateClient.getRateFromOmr(currency);
            int decimalPlaces = java.util.Currency.getInstance(currency).getDefaultFractionDigits();

            BigDecimal convertedPrice = originalPrice.multiply(rate).setScale(decimalPlaces, RoundingMode.HALF_UP);

            return toResponse(product, convertedPrice, currency);
        } catch (Exception exception) {
            log.warn("Currency conversion to {} failed; returning OMR price", currency, exception);
            return toResponse(product, originalPrice, "OMR");
        }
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
        return toResponse(product, product.getPrice(), "OMR");
    }

    private ProductResponse toResponse(Product product, BigDecimal price, String currency) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                price,
                currency,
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
