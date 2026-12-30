package com.ecommerce.service.impl;

import com.ecommerce.dto.RazorpayPaymentResponse;
import com.ecommerce.dto.RazorpayWebhookRequest;
import com.ecommerce.exception.PaymentGatewayException;
import com.ecommerce.service.RazorpayService;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class RazorpayServiceImpl implements RazorpayService {
    private final RazorpayClient razorpayClient;
    private final String keySecret;
    private final String webhookSecret;

    public RazorpayServiceImpl(RazorpayClient razorpayClient,
                               @Value("${app.razorpay.key-secret}") String keySecret,
                               @Value("${app.razorpay.webhook-secret}") String webhookSecret) {
        this.razorpayClient = razorpayClient;
        this.keySecret = keySecret;
        this.webhookSecret = webhookSecret;
    }

    @Override
    public String createOrder(long amountInPaise, String currency, String receipt) {
        JSONObject request = new JSONObject()
                .put("amount", amountInPaise)
                .put("currency", currency)
                .put("receipt", receipt);
        try {
            return razorpayClient.orders.create(request).toJson().getString("id");
        } catch (RazorpayException e) {
            log.error("Razorpay order creation failed for receipt {}", receipt, e);
            throw new PaymentGatewayException("create the order", e);
        }
    }

    @Override
    public RazorpayPaymentResponse fetchPayment(String paymentId) {
        try {
            return toPayment(razorpayClient.payments.fetch(paymentId).toJson());
        } catch (RazorpayException e) {
            log.error("Razorpay payment fetch failed for {}", paymentId, e);
            throw new PaymentGatewayException("fetch the payment", e);
        }
    }

    @Override
    public boolean isValidPaymentSignature(String razorpayOrderId, String paymentId, String signature) {
        JSONObject attributes = new JSONObject()
                .put("razorpay_order_id", razorpayOrderId)
                .put("razorpay_payment_id", paymentId)
                .put("razorpay_signature", signature);
        try {
            return Utils.verifyPaymentSignature(attributes, keySecret);
        } catch (RazorpayException e) {
            log.warn("Could not verify the signature of payment {}", paymentId, e);
            return false;
        }
    }

    @Override
    public boolean isValidWebhookSignature(String payload, String signature) {
        if (signature == null) {
            return false;
        }
        try {
            return Utils.verifyWebhookSignature(payload, signature, webhookSecret);
        } catch (RazorpayException e) {
            log.warn("Could not verify a webhook signature", e);
            return false;
        }
    }

    @Override
    public RazorpayWebhookRequest parseWebhook(String payload) {
        JSONObject webhook = new JSONObject(payload);
        JSONObject body = webhook.optJSONObject("payload");
        JSONObject payment = body == null ? null : body.optJSONObject("payment");
        JSONObject entity = payment == null ? null : payment.optJSONObject("entity");
        return new RazorpayWebhookRequest(webhook.optString("event"),
                entity == null ? null : toPayment(entity));
    }

    private RazorpayPaymentResponse toPayment(JSONObject payment) {
        return new RazorpayPaymentResponse(
                payment.optString("id"),
                payment.optString("order_id"),
                payment.optString("status"),
                payment.optLong("amount"),
                payment.optString("currency"),
                payment.optString("error_description", null));
    }
}
