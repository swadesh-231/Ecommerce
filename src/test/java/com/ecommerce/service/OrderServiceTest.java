package com.ecommerce.service;

import com.ecommerce.dto.OrderRequest;
import com.ecommerce.entity.Address;
import com.ecommerce.entity.Cart;
import com.ecommerce.entity.CartItem;
import com.ecommerce.entity.Order;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.OrderStatus;
import com.ecommerce.entity.enums.PaymentMode;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.exception.EmptyCartException;
import com.ecommerce.exception.InsufficientStockException;
import com.ecommerce.exception.InvalidOrderStatusException;
import com.ecommerce.exception.UnauthorizedActionException;
import com.ecommerce.exception.UnsupportedPaymentMethodException;
import com.ecommerce.mapper.AddressMapperImpl;
import com.ecommerce.mapper.OrderMapperImpl;
import com.ecommerce.mapper.ProductMapperImpl;
import com.ecommerce.repository.AddressRepository;
import com.ecommerce.repository.CartRepository;
import com.ecommerce.repository.OrderItemRepository;
import com.ecommerce.repository.OrderRepository;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.service.impl.OrderServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderItemRepository orderItemRepository;
    @Mock
    private CartRepository cartRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private AddressRepository addressRepository;

    private OrderService orderService;

    private final User customer = user(1L, Role.CUSTOMER);
    private final User seller = user(2L, Role.SELLER);
    private final User admin = user(3L, Role.ADMIN);
    private final OrderRequest cashOrder = new OrderRequest(4L, PaymentMode.CASH_ON_DELIVERY);

    @BeforeEach
    void setUp() {
        orderService = new OrderServiceImpl(orderRepository, orderItemRepository, cartRepository,
                productRepository, addressRepository, new OrderMapperImpl(new ProductMapperImpl(), new AddressMapperImpl()));
    }

    @Test
    void onlyCashOnDeliveryIsAccepted() {
        assertThatThrownBy(() -> orderService.placeOrder(new OrderRequest(4L, PaymentMode.UPI), customer))
                .isInstanceOf(UnsupportedPaymentMethodException.class);
        verifyNoInteractions(cartRepository, orderRepository);
    }

    @Test
    void anotherUsersAddressCannotBeUsed() {
        when(addressRepository.findById(4L)).thenReturn(Optional.of(address(seller)));

        assertThatThrownBy(() -> orderService.placeOrder(cashOrder, customer))
                .isInstanceOf(UnauthorizedActionException.class);
        verifyNoInteractions(cartRepository, orderRepository);
    }

    @Test
    void anEmptyCartCannotBeOrdered() {
        when(addressRepository.findById(4L)).thenReturn(Optional.of(address(customer)));
        when(cartRepository.findWithLockByUser(customer))
                .thenReturn(Optional.of(Cart.builder().cartId(7L).user(customer).build()));

        assertThatThrownBy(() -> orderService.placeOrder(cashOrder, customer))
                .isInstanceOf(EmptyCartException.class);
        verifyNoInteractions(orderRepository);
    }

    @Test
    void anOrderBeyondTheStockIsRefused() {
        Product product = Product.builder().productId(10L).productName("Novel").quantity(1).build();
        Cart cart = Cart.builder().cartId(7L).user(customer).build();
        cart.addCartItem(CartItem.builder().product(product).quantity(2).productPrice(BigDecimal.TEN).build());
        when(addressRepository.findById(4L)).thenReturn(Optional.of(address(customer)));
        when(cartRepository.findWithLockByUser(customer)).thenReturn(Optional.of(cart));
        when(productRepository.findAllForUpdate(List.of(10L))).thenReturn(List.of(product));

        assertThatThrownBy(() -> orderService.placeOrder(cashOrder, customer))
                .isInstanceOf(InsufficientStockException.class);
        verify(orderRepository, never()).save(any(Order.class));
        assertThat(cart.getCartItems()).hasSize(1);
    }

    @Test
    void aDeliveredOrderCannotBeCancelled() {
        when(orderRepository.findWithLockByOrderId(20L)).thenReturn(Optional.of(order(OrderStatus.DELIVERED)));

        assertThatThrownBy(() -> orderService.updateStatus(20L, OrderStatus.CANCELLED, admin))
                .isInstanceOf(InvalidOrderStatusException.class);
        verifyNoInteractions(productRepository);
    }

    @Test
    void anOrderCannotMoveBackwards() {
        when(orderRepository.findWithLockByOrderId(20L)).thenReturn(Optional.of(order(OrderStatus.SHIPPED)));

        assertThatThrownBy(() -> orderService.updateStatus(20L, OrderStatus.PROCESSING, admin))
                .isInstanceOf(InvalidOrderStatusException.class);
    }

    @Test
    void aSellerCannotChangeAnOrderWithSomeoneElsesItems() {
        Order order = order(OrderStatus.ACCEPTED);
        when(orderRepository.findWithLockByOrderId(20L)).thenReturn(Optional.of(order));
        when(orderItemRepository.existsByOrderAndProductUserNot(order, seller)).thenReturn(true);

        assertThatThrownBy(() -> orderService.updateStatus(20L, OrderStatus.SHIPPED, seller))
                .isInstanceOf(UnauthorizedActionException.class);
        assertThat(order.getOrderStatus()).isEqualTo(OrderStatus.ACCEPTED);
    }

    private Order order(OrderStatus status) {
        return Order.builder().orderId(20L).user(customer).orderStatus(status).build();
    }

    private static Address address(User owner) {
        Address address = new Address("Main Street", "Tower One", "Kolkata", "West Bengal", "India", "700001");
        address.setAddressId(4L);
        address.setUser(owner);
        return address;
    }

    private static User user(Long id, Role role) {
        User user = new User("user" + id, "user" + id + "@example.com", "encoded");
        user.setUserId(id);
        user.getRoles().add(role);
        return user;
    }
}
