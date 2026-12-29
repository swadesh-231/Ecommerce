package com.ecommerce.service.impl;

import com.ecommerce.dto.AnalyticsResponse;
import com.ecommerce.entity.enums.OrderStatus;
import com.ecommerce.repository.OrderRepository;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnalyticsServiceImpl implements AnalyticsService {
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;

    @Override
    public AnalyticsResponse getAnalytics() {
        return new AnalyticsResponse(
                productRepository.count(),
                orderRepository.sumTotalAmountExcluding(OrderStatus.CANCELLED),
                orderRepository.count());
    }
}
