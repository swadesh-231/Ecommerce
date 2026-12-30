package com.ecommerce.repository;

import com.ecommerce.entity.Delivery;
import com.ecommerce.entity.Order;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.DeliveryStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DeliveryRepository extends JpaRepository<Delivery, Long> {

    boolean existsByOrder(Order order);

    Optional<Delivery> findByOrder(Order order);

    Page<Delivery> findByStatus(DeliveryStatus status, Pageable pageable);

    Page<Delivery> findByPartner(User partner, Pageable pageable);

    @Query("select d.order.orderId from Delivery d where d.deliveryId = :deliveryId")
    Optional<Long> findOrderId(@Param("deliveryId") Long deliveryId);
}
