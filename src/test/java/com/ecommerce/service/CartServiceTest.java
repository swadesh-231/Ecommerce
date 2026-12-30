package com.ecommerce.service;

import com.ecommerce.dto.CartItemRequest;
import com.ecommerce.dto.CartResponse;
import com.ecommerce.entity.Cart;
import com.ecommerce.entity.CartItem;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.exception.DuplicateItemException;
import com.ecommerce.exception.InsufficientStockException;
import com.ecommerce.exception.ResourceNotFoundException;
import com.ecommerce.exception.UnauthorizedActionException;
import com.ecommerce.mapper.CartMapperImpl;
import com.ecommerce.mapper.ProductMapperImpl;
import com.ecommerce.repository.CartRepository;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.service.impl.CartServiceImpl;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private CartRepository cartRepository;
    @Mock
    private ProductRepository productRepository;

    private CartService cartService;

    private final User owner = user(1L, Role.CUSTOMER);
    private final User stranger = user(2L, Role.CUSTOMER);
    private final Product novel = Product.builder().productId(10L).productName("Novel").quantity(2)
            .price(BigDecimal.TEN).specialPrice(BigDecimal.TEN).build();

    @BeforeEach
    void setUp() {
        cartService = new CartServiceImpl(cartRepository, productRepository,
                new CartMapperImpl(new ProductMapperImpl()));
    }

    @Test
    void addingBeyondTheStockIsRefused() {
        when(productRepository.findById(10L)).thenReturn(Optional.of(novel));

        assertThatThrownBy(() -> cartService.addProductToCart(10L, 3, owner))
                .isInstanceOf(InsufficientStockException.class);
        verifyNoInteractions(cartRepository);
    }

    @Test
    void incrementingBeyondTheStockIsRefused() {
        Cart cart = cartWithNovel(2);
        when(cartRepository.findByUser(owner)).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> cartService.changeQuantity(10L, 1, owner))
                .isInstanceOf(InsufficientStockException.class);
        assertThat(cart.getCartItems().getFirst().getQuantity()).isEqualTo(2);
    }

    @Test
    void anOutOfStockProductCanStillBeDecremented() {
        novel.setQuantity(0);
        when(cartRepository.findByUser(owner)).thenReturn(Optional.of(cartWithNovel(2)));

        CartResponse response = cartService.changeQuantity(10L, -1, owner);

        assertThat(response.cartItems().getFirst().quantity()).isEqualTo(1);
        assertThat(response.totalPrice()).isEqualByComparingTo("10");
    }

    @Test
    void anotherUsersCartCannotBeChanged() {
        Cart cart = cartWithNovel(1);
        when(cartRepository.findById(7L)).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> cartService.deleteProductFromCart(7L, 10L, stranger))
                .isInstanceOf(UnauthorizedActionException.class);
        assertThat(cart.getCartItems()).hasSize(1);
    }

    @Test
    void aUserCanRemoveAProductFromTheirOwnCart() {
        Cart cart = cartWithNovel(2);
        when(cartRepository.findByUser(owner)).thenReturn(Optional.of(cart));

        cartService.removeProductFromOwnCart(10L, owner);

        assertThat(cart.getCartItems()).isEmpty();
        assertThat(cart.getTotalPrice()).isEqualByComparingTo("0");
    }

    @Test
    void removingFromAMissingCartIsNotFound() {
        when(cartRepository.findByUser(owner)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.removeProductFromOwnCart(10L, owner))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void replacingACartRejectsARepeatedProduct() {
        List<CartItemRequest> items = List.of(new CartItemRequest(10L, 1), new CartItemRequest(10L, 1));

        assertThatThrownBy(() -> cartService.replaceCart(items, owner))
                .isInstanceOf(DuplicateItemException.class);
        verifyNoInteractions(cartRepository);
    }

    @Test
    void aUserWithoutACartGetsAnEmptyOne() {
        when(cartRepository.findByUser(owner)).thenReturn(Optional.empty());

        CartResponse response = cartService.getCart(owner);

        assertThat(response).isEqualTo(new CartResponse(null, BigDecimal.ZERO, List.of()));
    }

    private Cart cartWithNovel(int quantity) {
        Cart cart = Cart.builder().cartId(7L).user(owner).build();
        cart.addCartItem(CartItem.builder().cartItemId(1L).product(novel).quantity(quantity)
                .productPrice(BigDecimal.TEN).build());
        return cart;
    }

    private static User user(Long id, Role role) {
        User user = new User("user" + id, "user" + id + "@example.com", "encoded");
        user.setUserId(id);
        user.getRoles().add(role);
        return user;
    }
}
