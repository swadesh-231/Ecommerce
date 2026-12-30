package com.ecommerce.repository;

import com.ecommerce.dto.PaymentSummaryResponse;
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
import java.time.Instant;
import java.util.Collection;
import java.util.List;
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

    @Query("select coalesce(sum(o.totalAmount), 0) from Order o where o.orderStatus not in :excluded")
    BigDecimal sumTotalAmountExcluding(@Param("excluded") Collection<OrderStatus> excluded);

    @Query("select new com.ecommerce.dto.PaymentSummaryResponse(o.user.userId, o.totalAmount, o.orderStatus, "
            + "p.paymentMethod, p.paymentStatus, p.pgOrderId) from Order o join o.payment p where o.orderId = :orderId")
    Optional<PaymentSummaryResponse> findPaymentSummary(@Param("orderId") Long orderId);

    @Query("select o.orderId from Order o join o.payment p where p.pgOrderId = :pgOrderId")
    Optional<Long> findOrderIdByPgOrderId(@Param("pgOrderId") String pgOrderId);

    @Query("select o.orderId from Order o where o.orderStatus = :status and o.createdAt < :cutoff")
    List<Long> findIdsByStatusCreatedBefore(@Param("status") OrderStatus status, @Param("cutoff") Instant cutoff);
}