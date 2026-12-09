package com.redstack_bazaar.Merge_and_Prey.exception;

import com.redstack_bazaar.Merge_and_Prey.DTO.ApiErrorResponse;
import com.redstack_bazaar.Merge_and_Prey.Service.AdminService;
import com.redstack_bazaar.Merge_and_Prey.Service.AuthService;
import com.redstack_bazaar.Merge_and_Prey.Service.InvoiceService;
import com.redstack_bazaar.Merge_and_Prey.Service.OrderService;
import com.redstack_bazaar.Merge_and_Prey.category.CategoryValidationException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler({AuthService.InvalidSignupException.class, AdminService.InvalidAdminActionException.class,
            OrderService.InvalidOrderRequestException.class})
    public ResponseEntity<ApiErrorResponse> handleBadRequest(RuntimeException exception, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, exception.getMessage(), request);
    }

    @ExceptionHandler({AuthService.UserNotFoundException.class, AdminService.VendorNotFoundException.class,
            OrderService.ProductNotFoundException.class, OrderService.OrderNotFoundException.class,
            OrderService.UserNotFoundException.class, InvoiceService.InvoiceNotFoundException.class})
    public ResponseEntity<ApiErrorResponse> handleNotFound(RuntimeException exception, HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, exception.getMessage(), request);
    }

    @ExceptionHandler({AuthService.EmailAlreadyUsedException.class, OrderService.InsufficientStockException.class,
            AdminService.AccountInUseException.class})
    public ResponseEntity<ApiErrorResponse> handleConflict(RuntimeException exception, HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, exception.getMessage(), request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(
            AccessDeniedException exception, HttpServletRequest request) {
        return error(HttpStatus.FORBIDDEN, exception.getMessage(), request);
    }

    @ExceptionHandler(CategoryValidationException.class)
    public ResponseEntity<ApiErrorResponse> handleCategoryValidation(
            CategoryValidationException exception, HttpServletRequest request) {
        ApiErrorResponse response = new ApiErrorResponse(
                HttpStatus.BAD_REQUEST.value(), "Request validation failed", request.getRequestURI(),
                Map.of(exception.getField(), exception.getMessage()));
        return ResponseEntity.badRequest().body(response);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body,
                                                             HttpHeaders headers, HttpStatusCode status,
                                                             WebRequest request) {
        // Use a standard HTTP message by default to keep internal exception details out of the response.
        HttpStatus standardStatus = HttpStatus.resolve(status.value());
        String message = standardStatus == null ? "Request failed" : standardStatus.getReasonPhrase();
        Map<String, String> fieldErrors = Map.of();

        if (exception instanceof MethodArgumentNotValidException validationException) {
            message = "Request validation failed";
            // A field can fail multiple rules. Keep the first message for each field.
            Map<String, String> errors = new LinkedHashMap<>();
            validationException.getBindingResult().getFieldErrors().forEach(error -> errors.putIfAbsent(
                    error.getField(), Objects.toString(error.getDefaultMessage(), "Invalid value")));
            fieldErrors = errors;
        } else if (exception instanceof HttpMessageNotReadableException) {
            message = "Request body is missing or invalid JSON";
        } else if (exception instanceof ResponseStatusException responseException
                && status.is4xxClientError() && responseException.getReason() != null) {
            message = responseException.getReason();
        }

        String path = ((ServletWebRequest) request).getRequest().getRequestURI();
        ApiErrorResponse response = new ApiErrorResponse(status.value(), message, path, fieldErrors);
        // Replace the response body while keeping the status and headers Spring selected.
        return super.handleExceptionInternal(exception, response, headers, status, request);
    }

    private ResponseEntity<ApiErrorResponse> error(HttpStatus status, String message, HttpServletRequest request) {
        return ResponseEntity.status(status)
                .body(new ApiErrorResponse(status.value(), message, request.getRequestURI(), Map.of()));
    }
}
