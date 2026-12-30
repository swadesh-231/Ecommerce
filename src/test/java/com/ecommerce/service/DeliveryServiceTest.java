package com.ecommerce.service;

import com.ecommerce.dto.DeliveryDetailResponse;
import com.ecommerce.entity.Address;
import com.ecommerce.entity.Delivery;
import com.ecommerce.entity.Order;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.DeliveryStatus;
import com.ecommerce.entity.enums.OrderStatus;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.exception.DeliveryNotAvailableException;
import com.ecommerce.exception.UnauthorizedActionException;
import com.ecommerce.mapper.AddressMapperImpl;
import com.ecommerce.mapper.DeliveryMapperImpl;
import com.ecommerce.repository.DeliveryRepository;
import com.ecommerce.repository.OrderRepository;
import com.ecommerce.service.impl.DeliveryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeliveryServiceTest {

    @Mock
    private DeliveryRepository deliveryRepository;
    @Mock
    private OrderRepository orderRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private DeliveryService deliveryService;

    private final User partner = user(1L);
    private final User otherPartner = user(2L);

    @BeforeEach
    void setUp() {
        deliveryService = new DeliveryServiceImpl(deliveryRepository, orderRepository,
                new DeliveryMapperImpl(new AddressMapperImpl()), eventPublisher);
    }

    @Test
    void acceptingLocksTheOrderBeforeReadingTheDelivery() {
        Delivery delivery = delivery(DeliveryStatus.AVAILABLE, null);
        stubLockedLookup(delivery);

        deliveryService.accept(5L, partner);

        InOrder order = inOrder(orderRepository, deliveryRepository);
        order.verify(orderRepository).findWithLockByOrderId(20L);
        order.verify(deliveryRepository).findById(5L);
        assertThat(delivery.getPartner()).isEqualTo(partner);
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.ACCEPTED);
        assertThat(delivery.getAcceptedAt()).isNotNull();
    }

    @Test
    void aTakenDeliveryCannotBeAcceptedAgain() {
        Delivery delivery = delivery(DeliveryStatus.ACCEPTED, otherPartner);
        stubLockedLookup(delivery);

        assertThatThrownBy(() -> deliveryService.accept(5L, partner))
                .isInstanceOf(DeliveryNotAvailableException.class);
        assertThat(delivery.getPartner()).isEqualTo(otherPartner);
    }

    @Test
    void anotherPartnerCannotMoveTheDelivery() {
        Delivery delivery = delivery(DeliveryStatus.ACCEPTED, otherPartner);
        stubLockedLookup(delivery);

        assertThatThrownBy(() -> deliveryService.updateStatus(5L, DeliveryStatus.PICKED_UP, partner))
                .isInstanceOf(UnauthorizedActionException.class);
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.ACCEPTED);
    }

    @Test
    void pickingUpShipsTheOrder() {
        Delivery delivery = delivery(DeliveryStatus.ACCEPTED, partner);
        stubLockedLookup(delivery);

        deliveryService.updateStatus(5L, DeliveryStatus.PICKED_UP, partner);

        assertThat(delivery.getOrder().getOrderStatus()).isEqualTo(OrderStatus.SHIPPED);
    }

    @Test
    void anAddressWithoutCoordinatesIsNavigatedByItsText() {
        Delivery delivery = delivery(DeliveryStatus.ACCEPTED, partner);
        when(deliveryRepository.findById(5L)).thenReturn(Optional.of(delivery));

        DeliveryDetailResponse details = deliveryService.getDeliveryDetails(5L, partner);

        assertThat(details.navigationUrl()).isEqualTo("https://www.google.com/maps/dir/?api=1&destination="
                + "Tower+One%2C+Main+Street%2C+Kolkata%2C+West+Bengal%2C+700001%2C+India");
        assertThat(details.address().latitude()).isNull();
    }

    @Test
    void coordinatesNearZeroAreWrittenAsPlainDecimals() {
        Delivery delivery = delivery(DeliveryStatus.ACCEPTED, partner);
        delivery.getOrder().getAddress().setLatitude(0.00001);
        delivery.getOrder().getAddress().setLongitude(-0.000025);
        when(deliveryRepository.findById(5L)).thenReturn(Optional.of(delivery));

        assertThat(deliveryService.getDeliveryDetails(5L, partner).navigationUrl())
                .endsWith("destination=0.000010%2C-0.000025");
    }

    private void stubLockedLookup(Delivery delivery) {
        when(deliveryRepository.findOrderId(5L)).thenReturn(Optional.of(20L));
        when(orderRepository.findWithLockByOrderId(20L)).thenReturn(Optional.of(delivery.getOrder()));
        when(deliveryRepository.findById(5L)).thenReturn(Optional.of(delivery));
    }

    private Delivery delivery(DeliveryStatus status, User assigned) {
        Address address = new Address("Main Street", "Tower One", "Kolkata", "West Bengal", "India", "700001");
        Order order = Order.builder()
                .orderId(20L)
                .user(user(9L))
                .address(address)
                .orderStatus(OrderStatus.ACCEPTED)
                .build();
        return Delivery.builder().deliveryId(5L).order(order).partner(assigned).status(status).build();
    }

    private static User user(Long id) {
        User user = new User("user" + id, "user" + id + "@example.com", "encoded");
        user.setUserId(id);
        user.getRoles().add(Role.DELIVERY_PARTNER);
        return user;
    }
}
