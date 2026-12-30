package com.ecommerce.dto;

public record RazorpayOrderResponse(Long orderId, String keyId, String razorpayOrderId, long amount,
                                    String currency) {
}
