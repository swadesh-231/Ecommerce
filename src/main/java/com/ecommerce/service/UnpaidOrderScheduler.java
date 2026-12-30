package com.ecommerce.service;

import com.ecommerce.constants.AppConstants;
import com.ecommerce.entity.enums.OrderStatus;
import com.ecommerce.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class UnpaidOrderScheduler {
    private final OrderRepository orderRepository;
    private final OrderService orderService;

    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
    public void cancelUnpaidOrders() {
        Instant cutoff = Instant.now().minus(AppConstants.UNPAID_ORDER_TIMEOUT);
        for (Long orderId : orderRepository.findIdsByStatusCreatedBefore(OrderStatus.PENDING, cutoff)) {
            try {
                orderService.cancelUnpaidOrder(orderId);
            } catch (RuntimeException e) {
                log.error("Could not cancel unpaid order {}", orderId, e);
            }
        }
    }
}
