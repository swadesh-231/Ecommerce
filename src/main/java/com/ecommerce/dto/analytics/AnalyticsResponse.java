package com.ecommerce.dto.analytics;

import java.math.BigDecimal;

public record AnalyticsResponse(long productCount, BigDecimal totalRevenue, long totalOrders) {
}
