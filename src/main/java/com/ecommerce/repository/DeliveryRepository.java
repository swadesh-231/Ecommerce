package com.ecommerce.repository;

import com.ecommerce.entity.Delivery;
import com.ecommerce.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DeliveryRepository extends JpaRepository<Delivery, Long> {

    boolean existsByOrder(Order order);

    Optional<Delivery> findByOrder(Order order);
}
