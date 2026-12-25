package com.ecommerce.dto.product;

import java.math.BigDecimal;

public record ProductResponse(Long productId, String productName, String image, String description, int quantity,
                              BigDecimal price, BigDecimal discount, BigDecimal specialPrice) {
}
