package com.ecommerce.repository;

import com.ecommerce.entity.Address;
import com.ecommerce.entity.Order;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findWithLockByOrderId(Long orderId);

    @Query("select o from Order o where exists "
            + "(select i from OrderItem i where i.order = o and i.product.user = :seller)")
    Page<Order> findBySeller(@Param("seller") User seller, Pageable pageable);

    Page<Order> findByUser(User user, Pageable pageable);

    boolean existsByAddress(Address address);

    @Query("select coalesce(sum(o.totalAmount), 0) from Order o where o.orderStatus <> :excluded")
    BigDecimal sumTotalAmountExcluding(@Param("excluded") OrderStatus excluded);
}