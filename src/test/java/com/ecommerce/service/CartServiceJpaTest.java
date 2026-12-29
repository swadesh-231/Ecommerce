package com.ecommerce.service;

import com.ecommerce.dto.CartItemRequest;
import com.ecommerce.dto.CartItemResponse;
import com.ecommerce.dto.CartResponse;
import com.ecommerce.entity.Category;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.User;
import com.ecommerce.mapper.CartMapperImpl;
import com.ecommerce.mapper.ProductMapperImpl;
import com.ecommerce.service.impl.CartServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest
@Import({CartServiceImpl.class, CartMapperImpl.class, ProductMapperImpl.class})
class CartServiceJpaTest {

    @Autowired
    private CartService cartService;
    @Autowired
    private TestEntityManager entityManager;

    private User customer;
    private Long novelId;
    private Long atlasId;
    private Long globeId;

    @BeforeEach
    void setUp() {
        User seller = entityManager.persist(new User("seller", "seller@example.com", "encoded"));
        customer = entityManager.persist(new User("john", "john@example.com", "encoded"));
        Category books = entityManager.persist(Category.builder().categoryName("Books").build());
        novelId = persistProduct("Novel", "10.00", books, seller);
        atlasId = persistProduct("Atlas", "30.00", books, seller);
        globeId = persistProduct("Globe", "7.50", books, seller);
        flushAndClear();
    }

    @Test
    void addingProductsTotalsThemAndLeavesStockAlone() {
        cartService.addProductToCart(novelId, 2, customer);
        flushAndClear();
        CartResponse added = cartService.addProductToCart(atlasId, 1, customer);
        flushAndClear();

        assertThat(added.cartItems()).allSatisfy(item -> assertThat(item.cartItemId()).isNotNull());
        CartResponse cart = cartService.getCart(customer);
        flushAndClear();
        assertThat(cart.totalPrice()).isEqualByComparingTo("50.00");
        assertThat(entityManager.find(Product.class, novelId).getQuantity()).isEqualTo(5);
    }

    @Test
    void replacingKeepsUpdatesAddsAndRemovesItems() {
        cartService.replaceCart(List.of(new CartItemRequest(novelId, 1), new CartItemRequest(atlasId, 1)), customer);
        flushAndClear();

        cartService.replaceCart(List.of(new CartItemRequest(novelId, 3), new CartItemRequest(globeId, 2)), customer);
        flushAndClear();

        CartResponse cart = cartService.getCart(customer);
        assertThat(cart.cartItems())
                .extracting(item -> item.product().productName(), CartItemResponse::quantity)
                .containsExactlyInAnyOrder(
                        tuple("Novel", 3),
                        tuple("Globe", 2));
        assertThat(cart.totalPrice()).isEqualByComparingTo(new BigDecimal("45.00"));
    }

    @Test
    void decrementingToZeroRemovesTheItem() {
        cartService.addProductToCart(novelId, 1, customer);
        flushAndClear();

        cartService.changeQuantity(novelId, -1, customer);
        flushAndClear();

        CartResponse cart = cartService.getCart(customer);
        assertThat(cart.cartItems()).isEmpty();
        assertThat(cart.totalPrice()).isEqualByComparingTo("0");
    }

    private Long persistProduct(String name, String price, Category category, User seller) {
        return entityManager.persist(Product.builder().productName(name).description("A long story").quantity(5)
                .price(new BigDecimal(price)).specialPrice(new BigDecimal(price))
                .category(category).user(seller).build()).getProductId();
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
