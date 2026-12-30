package com.ecommerce.service.impl;

import com.ecommerce.entity.Delivery;
import com.ecommerce.entity.Order;
import com.ecommerce.entity.enums.DeliveryStatus;
import com.ecommerce.entity.enums.OrderStatus;
import com.ecommerce.mapper.DeliveryMapper;
import com.ecommerce.repository.DeliveryRepository;
import com.ecommerce.service.DeliveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DeliveryServiceImpl implements DeliveryService {

    private final DeliveryRepository deliveryRepository;
    private final DeliveryMapper deliveryMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public void createForPaidOrder(Order order) {
        if (deliveryRepository.existsByOrder(order)) {
            return;
        }
        Delivery delivery = deliveryRepository.save(Delivery.builder()
                .order(order)
                .status(DeliveryStatus.AVAILABLE)
                .build());
        eventPublisher.publishEvent(deliveryMapper.toResponse(delivery));
    }

    @Override
    @Transactional
    public void closeForOrder(Order order) {
        deliveryRepository.findByOrder(order)
                .filter(delivery -> delivery.getStatus() == DeliveryStatus.AVAILABLE || delivery.getStatus().isActive())
                .ifPresent(delivery -> close(delivery, order.getOrderStatus()));
    }

    private void close(Delivery delivery, OrderStatus orderStatus) {
        if (orderStatus == OrderStatus.DELIVERED && delivery.getStatus().isActive()) {
            delivery.setStatus(DeliveryStatus.DELIVERED);
            delivery.setDeliveredAt(Instant.now());
            return;
        }
        delivery.setStatus(DeliveryStatus.CANCELLED);
    }
}
