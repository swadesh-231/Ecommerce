package com.ecommerce.dto;

import com.ecommerce.entity.enums.OrderStatus;
import com.ecommerce.entity.enums.PaymentMode;
import com.ecommerce.entity.enums.PaymentStatus;

import java.math.BigDecimal;

public record PaymentSummaryResponse(Long userId, BigDecimal totalAmount, OrderStatus orderStatus,
                                     PaymentMode paymentMethod, PaymentStatus paymentStatus, String pgOrderId) {
}
