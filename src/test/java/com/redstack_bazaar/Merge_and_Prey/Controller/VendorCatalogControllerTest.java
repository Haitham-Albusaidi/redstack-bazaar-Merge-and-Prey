package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.Config.SecurityConfig;
import com.redstack_bazaar.Merge_and_Prey.DTO.ProductResponse;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Service.CatalogService;
import com.redstack_bazaar.Merge_and_Prey.enums.AuthProvider;
import com.redstack_bazaar.Merge_and_Prey.enums.Category;
import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import com.redstack_bazaar.Merge_and_Prey.security.AppUserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
@Import(SecurityConfig.class)
class VendorCatalogControllerTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private CatalogService catalog;

    @MockitoBean
    private UserDetailsService users;

    @Test
    void personalCatalogRequiresVendorRoleDespitePublicProductReads() throws Exception {
        mvc.perform(get("/api/products/mine")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/products/mine").header(HttpHeaders.AUTHORIZATION, credentials(Role.CUSTOMER)))
                .andExpect(status().isForbidden());
        verify(catalog, never()).getVendorProducts(any());

        UUID productId = UUID.randomUUID();
        when(catalog.getVendorProducts(any())).thenReturn(List.of(new ProductResponse(
                productId, "Desk", null, BigDecimal.TEN, "OMR", 2, Category.FURNITURE,
                null, null, "Oak", null, UUID.randomUUID())));

        mvc.perform(get("/api/products/mine").header(HttpHeaders.AUTHORIZATION, credentials(Role.VENDOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(productId.toString()));
    }

    private String credentials(Role role) {
        String email = role.name().toLowerCase(java.util.Locale.ROOT) + "@example.test";
        String password = "test-password";
        AppUser user = new AppUser(role.name(), email, passwordEncoder.encode(password), role, AuthProvider.LOCAL, true);
        user.setId(UUID.randomUUID());
        when(users.loadUserByUsername(email)).thenReturn(new AppUserPrincipal(user));
        return "Basic " + Base64.getEncoder().encodeToString((email + ":" + password).getBytes(StandardCharsets.UTF_8));
    }
}
