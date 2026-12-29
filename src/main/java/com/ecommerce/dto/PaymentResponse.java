package com.ecommerce.dto;

import com.ecommerce.entity.enums.PaymentMode;
import com.ecommerce.entity.enums.PaymentStatus;

public record PaymentResponse(Long paymentId, PaymentMode paymentMethod,
                              PaymentStatus paymentStatus, String pgPaymentId, String pgStatus,
                              String pgResponseMessage, String pgName) {
}
