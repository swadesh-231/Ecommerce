package com.ecommerce.dto;

public record RazorpayPaymentResponse(String id, String orderId, String status, long amount, String currency,
                                      String errorDescription) {
}
