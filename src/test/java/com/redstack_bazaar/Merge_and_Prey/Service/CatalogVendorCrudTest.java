package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.ProductRequest;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.Product;
import com.redstack_bazaar.Merge_and_Prey.Entities.VendorProfile;
import com.redstack_bazaar.Merge_and_Prey.category.CategoryRuleRegistry;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.enums.VendorStatus;
import com.redstack_bazaar.Merge_and_Prey.repository.AppUserRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.ProductRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.VendorProfileRepository;
import com.redstack_bazaar.Merge_and_Prey.security.AppUserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CatalogVendorCrudTest {
    private ProductRepository products;
    private VendorProfileRepository vendors;
    private AppUserRepository users;
    private CatalogService service;

    @BeforeEach
    void setUp() {
        products = mock(ProductRepository.class);
        vendors = mock(VendorProfileRepository.class);
        users = mock(AppUserRepository.class);

        // CatalogService has a no-argument constructor and @Autowired fields.
        service = new CatalogService();
        ReflectionTestUtils.setField(service, "products", products);
        ReflectionTestUtils.setField(service, "vendors", vendors);
        ReflectionTestUtils.setField(service, "users", users);
        ReflectionTestUtils.setField(service, "categoryRules", new CategoryRuleRegistry());
        ReflectionTestUtils.setField(
                service, "exchangeRateClient", mock(ExchangeRateClient.class));
    }

    @Test
    void approvedVendorCanCreateProduct() {
        AppUser owner = vendorUser();
        VendorProfile shop = shop(owner, VendorStatus.APPROVED);
        Authentication auth = authentication(owner);

        when(users.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(vendors.findByUser_Id(owner.getId())).thenReturn(Optional.of(shop));
        when(products.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));

        ProductRequest request = new ProductRequest(
                "Blocks", "Wooden blocks", new BigDecimal("8.000"), 5,
                Category.TOYS, null, null, null, 3, null
        );

        var result = service.create(request, auth);

        assertEquals("Blocks", result.name());
        assertEquals(Category.TOYS, result.category());
        verify(products).save(any(Product.class));
    }

    @Test
    void pendingVendorCannotCreateProduct() {
        AppUser owner = vendorUser();
        VendorProfile shop = shop(owner, VendorStatus.PENDING);

        when(users.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(vendors.findByUser_Id(owner.getId())).thenReturn(Optional.of(shop));

        ProductRequest request = new ProductRequest(
                "Blocks", null, new BigDecimal("8.000"), 5,
                Category.TOYS, null, null, null, 3, null
        );

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.create(request, authentication(owner))
        );

        assertEquals(403, error.getStatusCode().value());
        verify(products, never()).save(any());
    }

    @Test
    void vendorCannotUpdateAnotherVendorsProduct() {
        AppUser owner = vendorUser();
        AppUser otherVendor = vendorUser();
        VendorProfile ownerShop = shop(owner, VendorStatus.APPROVED);
        Product product = toyProduct(ownerShop);
        UUID productId = UUID.randomUUID();
        ReflectionTestUtils.setField(product, "id", productId);

        when(users.findById(otherVendor.getId())).thenReturn(Optional.of(otherVendor));
        when(products.findById(productId)).thenReturn(Optional.of(product));

        ProductRequest request = new ProductRequest(
                "Changed blocks", null, new BigDecimal("9.000"), 2,
                Category.TOYS, null, null, null, 4, null
        );

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.update(productId, request, authentication(otherVendor))
        );

        assertEquals(403, error.getStatusCode().value());
        verify(products, never()).save(any());
    }

    @Test
    void approvedOwnerCanUpdateAndDeleteOwnProduct() {
        AppUser owner = vendorUser();
        VendorProfile shop = shop(owner, VendorStatus.APPROVED);
        Product product = toyProduct(shop);
        UUID productId = UUID.randomUUID();
        ReflectionTestUtils.setField(product, "id", productId);

        when(users.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(products.findById(productId)).thenReturn(Optional.of(product));
        when(products.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));

        ProductRequest request = new ProductRequest(
                "Updated blocks", null, new BigDecimal("9.000"), 4,
                Category.TOYS, null, null, null, 4, null
        );

        var updated = service.update(productId, request, authentication(owner));

        assertEquals("Updated blocks", updated.name());
        assertEquals(new BigDecimal("9.000"), updated.price());

        service.delete(productId, authentication(owner));

        verify(products).save(product);
        verify(products).delete(product);
        verify(products).flush();
    }

    private AppUser vendorUser() {
        AppUser user = new AppUser(
                "Vendor", UUID.randomUUID() + "@example.test", "hash",
                Role.VENDOR, AuthProvider.LOCAL, true
        );
        user.setId(UUID.randomUUID());
        return user;
    }

    private VendorProfile shop(AppUser user, VendorStatus status) {
        VendorProfile shop = new VendorProfile("Test shop", user);
        shop.setStatus(status);
        return shop;
    }

    private Product toyProduct(VendorProfile shop) {
        Product product = new Product(
                "Blocks", new BigDecimal("8.000"), 5, Category.TOYS, shop
        );
        product.setMinAge(3);
        return product;
    }

    private Authentication authentication(AppUser user) {
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(new AppUserPrincipal(user));
        return authentication;
    }
}