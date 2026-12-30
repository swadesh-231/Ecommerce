package com.ecommerce.dto;

public record RazorpayWebhookRequest(String event, RazorpayPaymentResponse payment) {
}
