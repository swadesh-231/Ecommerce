package com.ecommerce.dto;

import com.ecommerce.entity.enums.PaymentMode;

public record PaymentResponse(Long paymentId, PaymentMode paymentMethod, String pgPaymentId, String pgStatus,
                              String pgResponseMessage, String pgName) {
}
