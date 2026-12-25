package com.ecommerce.dto.order;

import com.ecommerce.dto.product.ProductResponse;

import java.math.BigDecimal;

public record OrderItemResponse(Long orderItemId, ProductResponse product, int quantity, BigDecimal discount,
                                BigDecimal orderedProductPrice) {
}
