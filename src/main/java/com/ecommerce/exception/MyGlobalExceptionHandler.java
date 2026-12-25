package com.ecommerce.exception;

import com.ecommerce.dto.error.ApiError;
import com.ecommerce.dto.error.ApiResponse;
import com.ecommerce.exception.cart.EmptyCartException;
import com.ecommerce.exception.file.ImageUploadException;
import com.ecommerce.exception.order.InvalidOrderStatusException;
import com.ecommerce.exception.payment.PaymentFailedException;
import com.ecommerce.exception.product.InsufficientStockException;
import com.ecommerce.exception.user.InvalidTokenException;
import com.ecommerce.exception.user.UnauthorizedActionException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestControllerAdvice
public class MyGlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> myMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        Map<String, String> response = new HashMap<>();
        e.getBindingResult().getAllErrors().forEach(err -> {
            String fieldName = ((FieldError) err).getField();
            String message = err.getDefaultMessage();
            response.put(fieldName, message);
        });
        return new ResponseEntity<Map<String, String>>(response,
                HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> myResourceNotFoundException(ResourceNotFoundException e) {
        return buildResponse(HttpStatus.NOT_FOUND, e);
    }

    @ExceptionHandler(ResourceAlreadyExistsException.class)
    public ResponseEntity<ApiResponse<Void>> myResourceAlreadyExistsException(ResourceAlreadyExistsException e) {
        return buildResponse(HttpStatus.CONFLICT, e);
    }

    @ExceptionHandler(InsufficientStockException.class)
    public ResponseEntity<ApiResponse<Void>> myInsufficientStockException(InsufficientStockException e) {
        return buildResponse(HttpStatus.CONFLICT, e);
    }

    @ExceptionHandler(EmptyCartException.class)
    public ResponseEntity<ApiResponse<Void>> myEmptyCartException(EmptyCartException e) {
        return buildResponse(HttpStatus.BAD_REQUEST, e);
    }

    @ExceptionHandler(InvalidOrderStatusException.class)
    public ResponseEntity<ApiResponse<Void>> myInvalidOrderStatusException(InvalidOrderStatusException e) {
        return buildResponse(HttpStatus.CONFLICT, e);
    }

    @ExceptionHandler(PaymentFailedException.class)
    public ResponseEntity<ApiResponse<Void>> myPaymentFailedException(PaymentFailedException e) {
        return buildResponse(HttpStatus.PAYMENT_REQUIRED, e);
    }

    @ExceptionHandler(UnauthorizedActionException.class)
    public ResponseEntity<ApiResponse<Void>> myUnauthorizedActionException(UnauthorizedActionException e) {
        return buildResponse(HttpStatus.FORBIDDEN, e);
    }

    @ExceptionHandler(InvalidTokenException.class)
    public ResponseEntity<ApiResponse<Void>> myInvalidTokenException(InvalidTokenException e) {
        return buildResponse(HttpStatus.UNAUTHORIZED, e);
    }

    @ExceptionHandler(ImageUploadException.class)
    public ResponseEntity<ApiResponse<Void>> myImageUploadException(ImageUploadException e) {
        return buildResponse(HttpStatus.BAD_GATEWAY, e);
    }

    @ExceptionHandler(APIException.class)
    public ResponseEntity<ApiResponse<Void>> myAPIException(APIException e) {
        return buildResponse(HttpStatus.BAD_REQUEST, e);
    }

    private ResponseEntity<ApiResponse<Void>> buildResponse(HttpStatus status, RuntimeException e) {
        ApiError error = new ApiError(status.name(), e.getMessage(), List.of());
        return new ResponseEntity<>(ApiResponse.failure(Instant.now(), error), status);
    }
}
