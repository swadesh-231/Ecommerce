package com.ecommerce.service;

import com.ecommerce.dto.OrderItemResponse;
import com.ecommerce.dto.OrderRequest;
import com.ecommerce.dto.OrderResponse;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.entity.Address;
import com.ecommerce.entity.Cart;
import com.ecommerce.entity.CartItem;
import com.ecommerce.entity.Category;
import com.ecommerce.entity.Order;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.OrderStatus;
import com.ecommerce.entity.enums.PaymentMode;
import com.ecommerce.entity.enums.PaymentStatus;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.exception.UnauthorizedActionException;
import com.ecommerce.mapper.AddressMapperImpl;
import com.ecommerce.mapper.OrderMapperImpl;
import com.ecommerce.mapper.ProductMapperImpl;
import com.ecommerce.service.impl.OrderServiceImpl;
import com.ecommerce.service.DeliveryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest
@Import({OrderServiceImpl.class, OrderMapperImpl.class, ProductMapperImpl.class, AddressMapperImpl.class})
class OrderServiceJpaTest {

    @Autowired
    private OrderService orderService;
    @Autowired
    private TestEntityManager entityManager;
    @MockitoBean
    private DeliveryService deliveryService;

    private User customer;
    private User bookSeller;
    private Long addressId;
    private Long cartId;
    private Long novelId;
    private Long globeId;

    @BeforeEach
    void setUp() {
        bookSeller = persistUser("books", Role.SELLER);
        User globeSeller = persistUser("globes", Role.SELLER);
        customer = persistUser("john", Role.CUSTOMER);
        Category category = entityManager.persist(Category.builder().categoryName("Books").build());
        Product novel = persistProduct("Novel", "10.00", category, bookSeller);
        Product globe = persistProduct("Globe", "7.50", category, globeSeller);
        novelId = novel.getProductId();
        globeId = globe.getProductId();

        Address address = new Address("Main Street", "Tower One", "Kolkata", "West Bengal", "India", "700001");
        address.setUser(customer);
        addressId = entityManager.persist(address).getAddressId();

        Cart cart = Cart.builder().user(customer).totalPrice(new BigDecimal("27.50")).build();
        cart.addCartItem(CartItem.builder().product(novel).quantity(2).productPrice(new BigDecimal("10.00")).build());
        cart.addCartItem(CartItem.builder().product(globe).quantity(1).productPrice(new BigDecimal("7.50")).build());
        cartId = entityManager.persist(cart).getCartId();
        flushAndClear();
    }

    @Test
    void placingAnOrderSavesItLowersStockAndEmptiesTheCart() {
        OrderResponse response = placeOrder();

        Order order = entityManager.find(Order.class, response.orderId());
        assertThat(order.getOrderItems()).hasSize(2);
        assertThat(order.getTotalAmount()).isEqualByComparingTo("27.50");
        assertThat(order.getOrderStatus()).isEqualTo(OrderStatus.ACCEPTED);
        assertThat(order.getPayment().getPaymentMethod()).isEqualTo(PaymentMode.CASH_ON_DELIVERY);
        assertThat(order.getPayment().getPaymentStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(stockOf(novelId)).isEqualTo(3);
        assertThat(stockOf(globeId)).isEqualTo(4);
        Cart cart = entityManager.find(Cart.class, cartId);
        assertThat(cart.getCartItems()).isEmpty();
        assertThat(cart.getTotalPrice()).isEqualByComparingTo("0");
    }

    @Test
    void cancellingPutsTheStockBack() {
        Long orderId = placeOrder().orderId();
        User admin = persistUser("admin", Role.ADMIN);
        flushAndClear();

        orderService.updateStatus(orderId, OrderStatus.CANCELLED, admin);
        flushAndClear();

        assertThat(stockOf(novelId)).isEqualTo(5);
        assertThat(stockOf(globeId)).isEqualTo(5);
        assertThat(entityManager.find(Order.class, orderId).getPayment().getPaymentStatus())
                .isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    void aSellerSeesOnlyTheirOwnItemsAndAmount() {
        placeOrder();

        PageResponse<OrderResponse> orders =
                orderService.getSellerOrders(bookSeller, 0, 10, "totalAmount", "asc");

        assertThat(orders.totalElements()).isEqualTo(1);
        OrderResponse order = orders.content().getFirst();
        assertThat(order.orderItems())
                .extracting(item -> item.product().productName(), OrderItemResponse::quantity)
                .containsExactly(tuple("Novel", 2));
        assertThat(order.totalAmount()).isEqualByComparingTo("20.00");
    }

    @Test
    void aSellerCannotUpdateAMixedOrderButCanUpdateTheirOwn() {
        Long mixedOrderId = placeOrder().orderId();

        assertThatThrownBy(() -> orderService.updateStatus(mixedOrderId, OrderStatus.SHIPPED, bookSeller))
                .isInstanceOf(UnauthorizedActionException.class);

        Cart cart = entityManager.find(Cart.class, cartId);
        cart.addCartItem(CartItem.builder().product(entityManager.find(Product.class, novelId)).quantity(1)
                .productPrice(new BigDecimal("10.00")).build());
        flushAndClear();
        Long ownOrderId = placeOrder().orderId();

        assertThat(orderService.updateStatus(ownOrderId, OrderStatus.SHIPPED, bookSeller).orderStatus())
                .isEqualTo(OrderStatus.SHIPPED);
    }

    private OrderResponse placeOrder() {
        OrderResponse response = orderService.placeOrder(
                new OrderRequest(addressId, PaymentMode.CASH_ON_DELIVERY), customer);
        flushAndClear();
        return response;
    }

    private int stockOf(Long productId) {
        return entityManager.find(Product.class, productId).getQuantity();
    }

    private User persistUser(String name, Role role) {
        User user = new User(name, name + "@example.com", "encoded");
        user.getRoles().add(role);
        return entityManager.persist(user);
    }

    private Product persistProduct(String name, String price, Category category, User seller) {
        return entityManager.persist(Product.builder().productName(name).description("A long story").quantity(5)
                .price(new BigDecimal(price)).specialPrice(new BigDecimal(price))
                .category(category).user(seller).build());
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
