package com.ecommerce.service;

import com.ecommerce.dto.OrderResponse;
import com.ecommerce.dto.PaymentVerificationRequest;
import com.ecommerce.dto.RazorpayOrderResponse;
import com.ecommerce.entity.User;

public interface PaymentService {
    RazorpayOrderResponse createRazorpayOrder(Long orderId, User user);

    OrderResponse verifyPayment(Long orderId, PaymentVerificationRequest request, User user);

    void handleWebhook(byte[] body, String signature);
}
