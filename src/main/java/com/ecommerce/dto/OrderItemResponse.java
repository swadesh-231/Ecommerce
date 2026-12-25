package com.ecommerce.dto;

import java.math.BigDecimal;

public record OrderItemResponse(Long orderItemId, ProductResponse product, int quantity, BigDecimal discount,
                                BigDecimal orderedProductPrice) {
}
