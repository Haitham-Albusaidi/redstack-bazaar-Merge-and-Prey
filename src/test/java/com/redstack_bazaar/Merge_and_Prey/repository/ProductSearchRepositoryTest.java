package com.redstack_bazaar.Merge_and_Prey.repository;

import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.Product;
import com.redstack_bazaar.Merge_and_Prey.Entities.VendorProfile;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class ProductSearchRepositoryTest {
    @Autowired ProductRepository products;
    @Autowired AppUserRepository users;
    @Autowired VendorProfileRepository vendors;

    @Test
    void combinedFiltersAreInclusiveAndPaginationReturnsNextPage() {
        String token = UUID.randomUUID().toString();
        AppUser owner = users.save(new AppUser(
                "Search test vendor", "search-" + token + "@example.test", "test-hash",
                Role.VENDOR, AuthProvider.LOCAL, true));
        VendorProfile vendor = vendors.save(new VendorProfile("Search shop " + token, owner));

        Product first = toy(vendor, "Lego " + token, "toy", "5.000");
        Product second = toy(vendor, "Blocks " + token, "LEGO pieces", "10.000");
        Product tooExpensive = toy(vendor, "LEGO set " + token, "toy", "11.000");
        Product wrongCategory = new Product(
                "LEGO chair " + token, new BigDecimal("7.000"), 2,
                Category.FURNITURE, vendor);
        wrongCategory.setMaterial("Oak");

        products.saveAllAndFlush(List.of(first, second, tooExpensive, wrongCategory));
        Sort sort = Sort.by(Sort.Order.asc("price"), Sort.Order.asc("id"));

        Page<Product> page0 = products.searchPublicProducts(
                Category.TOYS, "lego", "%lego%", new BigDecimal("5"),
                new BigDecimal("10"), PageRequest.of(0, 1, sort));

        assertEquals(2, page0.getTotalElements());
        assertEquals(2, page0.getTotalPages());
        assertEquals(first.getName(), page0.getContent().get(0).getName());

        Page<Product> page1 = products.searchPublicProducts(
                Category.TOYS, "lego", "%lego%", new BigDecimal("5"),
                new BigDecimal("10"), PageRequest.of(1, 1, sort));

        assertEquals(1, page1.getNumber());
        assertEquals(second.getName(), page1.getContent().get(0).getName());
    }

    @Test
    void unmatchedQueryReturnsEmptyPage() {
        String token = UUID.randomUUID().toString();
        Page<Product> result = products.searchPublicProducts(
                Category.TOYS, token, "%" + token + "%", null, null,
                PageRequest.of(0, 10));

        assertTrue(result.isEmpty());
        assertEquals(0, result.getTotalElements());
    }

    private Product toy(VendorProfile vendor, String name, String description, String price) {
        Product product = new Product(name, new BigDecimal(price), 3, Category.TOYS, vendor);
        product.setDescription(description);
        product.setMinAge(3);
        return product;
    }
}
