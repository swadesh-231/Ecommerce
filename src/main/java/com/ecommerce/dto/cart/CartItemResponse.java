package com.ecommerce.dto.cart;

import com.ecommerce.dto.product.ProductResponse;

import java.math.BigDecimal;

public record CartItemResponse(Long cartItemId, ProductResponse product, int quantity, BigDecimal discount,
                               BigDecimal productPrice) {
}
