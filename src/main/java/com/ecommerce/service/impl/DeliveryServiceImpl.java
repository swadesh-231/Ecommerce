package com.ecommerce.service.impl;

import com.ecommerce.dto.DeliveryDetailResponse;
import com.ecommerce.dto.DeliveryResponse;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.entity.Delivery;
import com.ecommerce.entity.Order;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.DeliveryStatus;
import com.ecommerce.entity.enums.OrderStatus;
import com.ecommerce.exception.DeliveryNotAvailableException;
import com.ecommerce.exception.InvalidDeliveryStatusException;
import com.ecommerce.exception.ResourceNotFoundException;
import com.ecommerce.exception.UnauthorizedActionException;
import com.ecommerce.lib.PageRequests;
import com.ecommerce.mapper.DeliveryMapper;
import com.ecommerce.repository.DeliveryRepository;
import com.ecommerce.repository.OrderRepository;
import com.ecommerce.service.DeliveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DeliveryServiceImpl implements DeliveryService {
    private static final Set<String> SORTABLE_FIELDS = Set.of("deliveryId", "createdAt", "status");

    private final DeliveryRepository deliveryRepository;
    private final OrderRepository orderRepository;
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

    @Override
    public PageResponse<DeliveryResponse> getAvailableDeliveries(int pageNumber, int pageSize,
                                                                 String sortBy, String sortOrder) {
        PageRequest pageRequest = PageRequests.of(pageNumber, pageSize, sortBy, sortOrder, SORTABLE_FIELDS);
        return PageResponse.of(deliveryRepository.findByStatus(DeliveryStatus.AVAILABLE, pageRequest)
                .map(deliveryMapper::toResponse));
    }

    @Override
    public PageResponse<DeliveryResponse> getPartnerDeliveries(User partner, int pageNumber, int pageSize,
                                                               String sortBy, String sortOrder) {
        PageRequest pageRequest = PageRequests.of(pageNumber, pageSize, sortBy, sortOrder, SORTABLE_FIELDS);
        return PageResponse.of(deliveryRepository.findByPartner(partner, pageRequest)
                .map(deliveryMapper::toResponse));
    }

    @Override
    public DeliveryDetailResponse getDeliveryDetails(Long deliveryId, User partner) {
        Delivery delivery = findDelivery(deliveryId);
        if (!partner.equals(delivery.getPartner()) || !delivery.getStatus().isActive()) {
            throw new UnauthorizedActionException("view", "delivery", deliveryId);
        }
        return deliveryMapper.toDetailResponse(delivery);
    }

    @Override
    @Transactional
    public DeliveryResponse accept(Long deliveryId, User partner) {
        lockOrderOf(deliveryId);
        Delivery delivery = findDelivery(deliveryId);
        if (delivery.getStatus() != DeliveryStatus.AVAILABLE) {
            throw new DeliveryNotAvailableException(deliveryId);
        }
        delivery.setPartner(partner);
        delivery.setStatus(DeliveryStatus.ACCEPTED);
        delivery.setAcceptedAt(Instant.now());
        return deliveryMapper.toResponse(delivery);
    }

    @Override
    @Transactional
    public DeliveryResponse updateStatus(Long deliveryId, DeliveryStatus status, User partner) {
        Order order = lockOrderOf(deliveryId);
        Delivery delivery = findDelivery(deliveryId);
        if (!partner.equals(delivery.getPartner())) {
            throw new UnauthorizedActionException("update", "delivery", deliveryId);
        }
        if (!delivery.getStatus().canMoveTo(status)) {
            throw new InvalidDeliveryStatusException(deliveryId, delivery.getStatus().name(), status.name());
        }
        delivery.setStatus(status);
        if (status == DeliveryStatus.PICKED_UP) {
            moveForward(order, OrderStatus.SHIPPED);
        } else if (status == DeliveryStatus.DELIVERED) {
            delivery.setDeliveredAt(Instant.now());
            moveForward(order, OrderStatus.DELIVERED);
        }
        return deliveryMapper.toResponse(delivery);
    }

    private void close(Delivery delivery, OrderStatus orderStatus) {
        if (orderStatus == OrderStatus.DELIVERED && delivery.getStatus().isActive()) {
            delivery.setStatus(DeliveryStatus.DELIVERED);
            delivery.setDeliveredAt(Instant.now());
            return;
        }
        delivery.setStatus(DeliveryStatus.CANCELLED);
    }

    private void moveForward(Order order, OrderStatus status) {
        if (order.getOrderStatus().canMoveTo(status)) {
            order.setOrderStatus(status);
        }
    }

    private Order lockOrderOf(Long deliveryId) {
        Long orderId = deliveryRepository.findOrderId(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery", "deliveryId", deliveryId));
        return orderRepository.findWithLockByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "orderId", orderId));
    }

    private Delivery findDelivery(Long deliveryId) {
        return deliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery", "deliveryId", deliveryId));
    }
}
