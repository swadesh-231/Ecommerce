package com.ecommerce.exception;

import com.ecommerce.dto.ApiError;
import com.ecommerce.dto.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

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

    // constraints on path variables and list elements raise this instead of MethodArgumentNotValidException
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<Map<String, String>> myHandlerMethodValidationException(HandlerMethodValidationException e) {
        Map<String, String> response = new HashMap<>();
        e.getParameterValidationResults().forEach(result -> {
            if (result instanceof ParameterErrors errors) {
                String prefix = errors.getContainerIndex() == null ? "" : "[" + errors.getContainerIndex() + "].";
                errors.getFieldErrors()
                        .forEach(err -> response.put(prefix + err.getField(), err.getDefaultMessage()));
            } else {
                String parameterName = result.getMethodParameter().getParameterName();
                result.getResolvableErrors()
                        .forEach(err -> response.put(parameterName, err.getDefaultMessage()));
            }
        });
        return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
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

    @ExceptionHandler(ResourceInUseException.class)
    public ResponseEntity<ApiResponse<Void>> myResourceInUseException(ResourceInUseException e) {
        return buildResponse(HttpStatus.CONFLICT, e);
    }

    @ExceptionHandler(DuplicateItemException.class)
    public ResponseEntity<ApiResponse<Void>> myDuplicateItemException(DuplicateItemException e) {
        return buildResponse(HttpStatus.BAD_REQUEST, e);
    }

    @ExceptionHandler(InvalidFileException.class)
    public ResponseEntity<ApiResponse<Void>> myInvalidFileException(InvalidFileException e) {
        return buildResponse(HttpStatus.BAD_REQUEST, e);
    }

    @ExceptionHandler(UnsupportedPaymentMethodException.class)
    public ResponseEntity<ApiResponse<Void>> myUnsupportedPaymentMethodException(UnsupportedPaymentMethodException e) {
        return buildResponse(HttpStatus.BAD_REQUEST, e);
    }

    @ExceptionHandler(InvalidRequestParameterException.class)
    public ResponseEntity<ApiResponse<Void>> myInvalidRequestParameterException(InvalidRequestParameterException e) {
        return buildResponse(HttpStatus.BAD_REQUEST, e);
    }

    @ExceptionHandler(OrderNotPayableException.class)
    public ResponseEntity<ApiResponse<Void>> myOrderNotPayableException(OrderNotPayableException e) {
        return buildResponse(HttpStatus.CONFLICT, e);
    }

    @ExceptionHandler(InvalidWebhookSignatureException.class)
    public ResponseEntity<ApiResponse<Void>> myInvalidWebhookSignatureException(InvalidWebhookSignatureException e) {
        return buildResponse(HttpStatus.BAD_REQUEST, e);
    }

    @ExceptionHandler(PaymentGatewayException.class)
    public ResponseEntity<ApiResponse<Void>> myPaymentGatewayException(PaymentGatewayException e) {
        return buildResponse(HttpStatus.BAD_GATEWAY, e);
    }

    @ExceptionHandler(DeliveryNotAvailableException.class)
    public ResponseEntity<ApiResponse<Void>> myDeliveryNotAvailableException(DeliveryNotAvailableException e) {
        return buildResponse(HttpStatus.CONFLICT, e);
    }

    @ExceptionHandler(InvalidDeliveryStatusException.class)
    public ResponseEntity<ApiResponse<Void>> myInvalidDeliveryStatusException(InvalidDeliveryStatusException e) {
        return buildResponse(HttpStatus.CONFLICT, e);
    }

    private ResponseEntity<ApiResponse<Void>> buildResponse(HttpStatus status, RuntimeException e) {
        ApiError error = new ApiError(status.name(), e.getMessage(), List.of());
        return new ResponseEntity<>(ApiResponse.failure(Instant.now(), error), status);
    }
}
