package com.ecommerce.dto;

import java.math.BigDecimal;

public record AnalyticsResponse(long productCount, BigDecimal totalRevenue, long totalOrders) {
}
