package com.ecommerce.service;

import com.ecommerce.dto.CartItemRequest;
import com.ecommerce.dto.CartResponse;
import com.ecommerce.entity.User;

import java.util.List;

public interface CartService {
    CartResponse addProductToCart(Long productId, int quantity, User user);

    CartResponse replaceCart(List<CartItemRequest> items, User user);

    List<CartResponse> getAllCarts();

    CartResponse getCart(User user);

    CartResponse changeQuantity(Long productId, int change, User user);

    String deleteProductFromCart(Long cartId, Long productId, User user);

    String removeProductFromOwnCart(Long productId, User user);
}
