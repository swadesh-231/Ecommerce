package com.ecommerce.service;

import com.ecommerce.dto.AnalyticsResponse;
import com.ecommerce.entity.Address;
import com.ecommerce.entity.Order;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.OrderStatus;
import com.ecommerce.service.impl.AnalyticsServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(AnalyticsServiceImpl.class)
class AnalyticsServiceJpaTest {

    @Autowired
    private AnalyticsService analyticsService;
    @Autowired
    private TestEntityManager entityManager;

    @Test
    void revenueIsZeroWithoutOrders() {
        AnalyticsResponse analytics = analyticsService.getAnalytics();

        assertThat(analytics.totalRevenue()).isEqualByComparingTo("0");
        assertThat(analytics.totalOrders()).isZero();
        assertThat(analytics.productCount()).isZero();
    }

    @Test
    void cancelledOrdersAreNotRevenue() {
        User customer = entityManager.persist(new User("john", "john@example.com", "encoded"));
        Address address = new Address("Main Street", "Tower One", "Kolkata", "West Bengal", "India", "700001");
        address.setUser(customer);
        entityManager.persist(address);
        persistOrder(customer, address, OrderStatus.ACCEPTED, "20.50");
        persistOrder(customer, address, OrderStatus.CANCELLED, "99.00");
        persistOrder(customer, address, OrderStatus.PENDING, "55.00");
        entityManager.flush();

        AnalyticsResponse analytics = analyticsService.getAnalytics();

        assertThat(analytics.totalRevenue()).isEqualByComparingTo("20.50");
        assertThat(analytics.totalOrders()).isEqualTo(3);
    }

    private void persistOrder(User customer, Address address, OrderStatus status, String amount) {
        entityManager.persist(Order.builder()
                .user(customer)
                .email(customer.getEmail())
                .address(address)
                .orderDate(LocalDate.now())
                .orderStatus(status)
                .totalAmount(new BigDecimal(amount))
                .build());
    }
}
