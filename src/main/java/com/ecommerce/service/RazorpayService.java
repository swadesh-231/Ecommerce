package com.ecommerce.service;

import com.ecommerce.dto.RazorpayPaymentResponse;
import com.ecommerce.dto.RazorpayWebhookRequest;

public interface RazorpayService {
    String createOrder(long amountInPaise, String currency, String receipt);

    RazorpayPaymentResponse fetchPayment(String paymentId);

    boolean isValidPaymentSignature(String razorpayOrderId, String paymentId, String signature);

    boolean isValidWebhookSignature(String payload, String signature);

    RazorpayWebhookRequest parseWebhook(String payload);
}
