package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.ProductPageResponse;
import com.redstack_bazaar.Merge_and_Prey.category.CategoryRuleRegistry;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import com.redstack_bazaar.Merge_and_Prey.repository.AppUserRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.ProductRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.VendorProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CatalogSearchTest {
    private ProductRepository products;
    private CatalogService service;

    @BeforeEach
    void setUp() {
        products = mock(ProductRepository.class);
        service = new CatalogService();

        // CatalogService uses a no-argument constructor and @Autowired fields.
        ReflectionTestUtils.setField(service, "products", products);
        ReflectionTestUtils.setField(service, "vendors", mock(VendorProfileRepository.class));
        ReflectionTestUtils.setField(service, "users", mock(AppUserRepository.class));
        ReflectionTestUtils.setField(service, "categoryRules", new CategoryRuleRegistry());
        ReflectionTestUtils.setField(service, "exchangeRateClient", mock(ExchangeRateClient.class));
    }

    @Test
    void combinedFiltersArePassedAndMetadataReturned() {
        Pageable pageable = PageRequest.of(
                0, 2, Sort.by(Sort.Order.asc("price"), Sort.Order.asc("id")));
        when(products.searchPublicProducts(
                eq(Category.TOYS), eq("lego"), eq("%lego%"),
                eq(new BigDecimal("5")), eq(new BigDecimal("50")), eq(pageable)
        )).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        ProductPageResponse result = service.searchPublicProducts(
                Category.TOYS, " LEGO ", new BigDecimal("5"), new BigDecimal("50"),
                0, 2, "price,asc");

        assertEquals(0, result.page());
        assertEquals(2, result.size());
        assertEquals(0, result.totalElements());
        assertEquals(0, result.totalPages());
        verify(products).searchPublicProducts(
                Category.TOYS, "lego", "%lego%", new BigDecimal("5"),
                new BigDecimal("50"), pageable);
    }

    @Test
    void blankQueryIsOmittedAndDefaultsAreApplied() {
        when(products.searchPublicProducts(
                isNull(), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)
        )).thenReturn(Page.empty());

        service.searchPublicProducts(null, "  ", null, null, null, null, null);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(products).searchPublicProducts(
                isNull(), isNull(), isNull(), isNull(), isNull(), captor.capture());
        assertEquals(0, captor.getValue().getPageNumber());
        assertEquals(20, captor.getValue().getPageSize());
    }

    @Test
    void requestedPageAndSortHaveIdTieBreaker() {
        when(products.searchPublicProducts(
                isNull(), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)
        )).thenReturn(Page.empty());

        service.searchPublicProducts(null, null, null, null, 1, 3, "name,desc");

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(products).searchPublicProducts(
                isNull(), isNull(), isNull(), isNull(), isNull(), captor.capture());

        Pageable pageable = captor.getValue();
        assertEquals(1, pageable.getPageNumber());
        assertEquals(3, pageable.getPageSize());
        assertEquals(List.of("name", "id"),
                pageable.getSort().stream().map(Sort.Order::getProperty).toList());
        assertTrue(pageable.getSort().getOrderFor("name").isDescending());
        assertTrue(pageable.getSort().getOrderFor("id").isDescending());
    }

    @Test
    void invalidPricePageSizeAndSortInputsReturn400() {
        assertBadRequest(() -> service.searchPublicProducts(
                null, null, new BigDecimal("50"), new BigDecimal("10"), 0, 20, "price"));
        assertBadRequest(() -> service.searchPublicProducts(
                null, null, new BigDecimal("-1"), null, 0, 20, "price"));
        assertBadRequest(() -> service.searchPublicProducts(
                null, null, null, null, -1, 20, "price"));
        assertBadRequest(() -> service.searchPublicProducts(
                null, null, null, null, 0, 101, "price"));
        assertBadRequest(() -> service.searchPublicProducts(
                null, null, null, null, 0, 20, "stock"));

        verifyNoInteractions(products);
    }

    private void assertBadRequest(Runnable action) {
        ResponseStatusException error = assertThrows(ResponseStatusException.class, action::run);
        assertEquals(400, error.getStatusCode().value());
    }
}
