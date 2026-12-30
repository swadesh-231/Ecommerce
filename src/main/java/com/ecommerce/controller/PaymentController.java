package com.ecommerce.controller;

import com.ecommerce.dto.OrderResponse;
import com.ecommerce.dto.PaymentVerificationRequest;
import com.ecommerce.dto.RazorpayOrderResponse;
import com.ecommerce.entity.User;
import com.ecommerce.lib.AuthUtil;
import com.ecommerce.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class PaymentController {
    private final AuthUtil authUtil;
    private final PaymentService paymentService;

    @PostMapping("/orders/{orderId}/payment")
    public ResponseEntity<RazorpayOrderResponse> createRazorpayOrder(@PathVariable Long orderId) {
        User user = authUtil.loggedInUser();
        return ResponseEntity.ok(paymentService.createRazorpayOrder(orderId, user));
    }

    @PostMapping("/orders/{orderId}/payment/verify")
    public ResponseEntity<OrderResponse> verifyPayment(@PathVariable Long orderId,
                                                       @Valid @RequestBody PaymentVerificationRequest request) {
        User user = authUtil.loggedInUser();
        return ResponseEntity.ok(paymentService.verifyPayment(orderId, request, user));
    }

    @PostMapping("/webhooks/razorpay")
    public ResponseEntity<Void> razorpayWebhook(
            @RequestBody byte[] body,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature) {
        paymentService.handleWebhook(body, signature);
        return ResponseEntity.ok().build();
    }
}
