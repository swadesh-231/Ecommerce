package com.ecommerce.dto;

import java.math.BigDecimal;

public record CartItemResponse(Long cartItemId, ProductResponse product, int quantity, BigDecimal discount,
                               BigDecimal productPrice) {
}
