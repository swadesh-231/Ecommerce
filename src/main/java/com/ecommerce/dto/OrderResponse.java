package com.ecommerce.dto;

import com.ecommerce.entity.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record OrderResponse(Long orderId, String email, List<OrderItemResponse> orderItems, LocalDate orderDate,
                            PaymentResponse payment, BigDecimal totalAmount, OrderStatus orderStatus, Long addressId,
                            AddressResponse shippingAddress) {
}
