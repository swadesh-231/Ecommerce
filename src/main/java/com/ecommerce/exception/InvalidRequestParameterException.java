package com.ecommerce.exception;

public class InvalidRequestParameterException extends RuntimeException {
    String parameterName;
    String value;
    String reason;

    public InvalidRequestParameterException() {
    }

    public InvalidRequestParameterException(String parameterName, String value, String reason) {
        super("Invalid value for %s: %s, %s".formatted(parameterName, value, reason));
        this.parameterName = parameterName;
        this.value = value;
        this.reason = reason;
    }
}
