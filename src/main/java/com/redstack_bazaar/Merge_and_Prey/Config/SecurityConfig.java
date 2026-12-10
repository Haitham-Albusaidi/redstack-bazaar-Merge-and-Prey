package com.redstack_bazaar.Merge_and_Prey.Config;

import com.redstack_bazaar.Merge_and_Prey.security.JsonAccessDeniedHandler;
import com.redstack_bazaar.Merge_and_Prey.security.JsonAuthenticationEntryPoint;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * HTTP Basic security backed by users stored in Oracle.
 * Roles are checked on each endpoint with @PreAuthorize.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@OpenAPIDefinition(security = @SecurityRequirement(name = "basicAuth"))
@SecurityScheme(name = "basicAuth", type = SecuritySchemeType.HTTP, scheme = "basic")
public class SecurityConfig {

	// Hashes passwords with BCrypt
	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	// Public routes are listed here, every other route needs a login (401 JSON), missing roles give 403 JSON
	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		JsonAuthenticationEntryPoint entryPoint = new JsonAuthenticationEntryPoint();
		http
				.csrf(csrf -> csrf.disable())
				.httpBasic(basic -> basic.authenticationEntryPoint(entryPoint))
				.exceptionHandling(errors -> errors
						.authenticationEntryPoint(entryPoint)
						.accessDeniedHandler(new JsonAccessDeniedHandler()))
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> auth
						.requestMatchers(
								"/docs",
								"/docs/**",
								"/swagger-ui.html",
								"/swagger-ui/**",
								"/v3/api-docs/**",
								"/error"
						).permitAll()
						.requestMatchers(HttpMethod.GET, "/", "/index.html", "/storefront.css", "/storefront.js", "/bazaar-stall.svg").permitAll()
						.requestMatchers(HttpMethod.HEAD, "/", "/index.html", "/storefront.css", "/storefront.js", "/bazaar-stall.svg").permitAll()
						.requestMatchers(HttpMethod.GET, "/api/scanner/decode").permitAll()
						.requestMatchers(HttpMethod.POST, "/api/auth/signup").permitAll()
						.requestMatchers("/api/products/mine").hasRole("VENDOR")
						.requestMatchers(HttpMethod.GET, "/api/products", "/api/products/**").permitAll()
						.requestMatchers("/api/admin/**").hasRole("ADMIN")
						.anyRequest().authenticated()
				);
		return http.build();
	}
}
