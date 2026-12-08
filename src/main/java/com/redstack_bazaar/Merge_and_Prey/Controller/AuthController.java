package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.DTO.ApiErrorResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.SignupRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.UserResponse;
import com.redstack_bazaar.Merge_and_Prey.Service.AuthService;
import com.redstack_bazaar.Merge_and_Prey.security.AppUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Sign-up and the signed-in user. Sign-in itself is HTTP Basic on every request.
 */
@RestController
public class AuthController {

	private final AuthService authService;

	// Injects the auth service
	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	// Creates a new customer or vendor account, vendors start PENDING
	@PostMapping("/api/auth/signup")
	public ResponseEntity<UserResponse> signup(@Valid @RequestBody SignupRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(authService.signup(request));
	}

	// Returns the signed-in user and role
	@GetMapping("/api/me")
	public ResponseEntity<UserResponse> me(@AuthenticationPrincipal AppUserPrincipal principal) {
		return ResponseEntity.ok(authService.getCurrentUser(principal.getId()));
	}

	// Returns 409 when the email is already registered
	@ExceptionHandler(AuthService.EmailAlreadyUsedException.class)
	public ResponseEntity<ApiErrorResponse> handleEmailUsed(AuthService.EmailAlreadyUsedException ex, HttpServletRequest request) {
		return error(HttpStatus.CONFLICT, ex.getMessage(), request);
	}

	// Returns 400 when the role or vendor data is not allowed
	@ExceptionHandler(AuthService.InvalidSignupException.class)
	public ResponseEntity<ApiErrorResponse> handleInvalidSignup(AuthService.InvalidSignupException ex, HttpServletRequest request) {
		return error(HttpStatus.BAD_REQUEST, ex.getMessage(), request);
	}

	// Returns 404 when the signed-in user no longer exists
	@ExceptionHandler(AuthService.UserNotFoundException.class)
	public ResponseEntity<ApiErrorResponse> handleUserNotFound(AuthService.UserNotFoundException ex, HttpServletRequest request) {
		return error(HttpStatus.NOT_FOUND, ex.getMessage(), request);
	}

	// Builds the shared error JSON
	private ResponseEntity<ApiErrorResponse> error(HttpStatus status, String message, HttpServletRequest request) {
		return ResponseEntity.status(status)
				.body(new ApiErrorResponse(status.value(), message, request.getRequestURI(), Map.of()));
	}
}
