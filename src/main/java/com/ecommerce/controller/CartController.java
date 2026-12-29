package com.ecommerce.controller;

import com.ecommerce.dto.CartItemRequest;
import com.ecommerce.dto.CartResponse;
import com.ecommerce.entity.User;
import com.ecommerce.exception.APIException;
import com.ecommerce.lib.AuthUtil;
import com.ecommerce.service.CartService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class CartController {
    private final AuthUtil authUtil;
    private final CartService cartService;

    @PostMapping("/cart/create")
    public ResponseEntity<String> createOrUpdateCart(@RequestBody List<@NotNull @Valid CartItemRequest> items) {
        User user = authUtil.loggedInUser();
        cartService.replaceCart(items, user);
        return new ResponseEntity<>("Cart created/updated with the new items successfully", HttpStatus.CREATED);
    }

    @PostMapping("/carts/products/{productId}/quantity/{quantity}")
    public ResponseEntity<CartResponse> addProductToCart(@PathVariable Long productId,
                                                         @PathVariable @Positive int quantity) {
        User user = authUtil.loggedInUser();
        return new ResponseEntity<>(cartService.addProductToCart(productId, quantity, user), HttpStatus.CREATED);
    }

    @GetMapping("/carts")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<CartResponse>> getCarts() {
        return ResponseEntity.ok(cartService.getAllCarts());
    }

    @GetMapping("/carts/users/cart")
    public ResponseEntity<CartResponse> getUserCart() {
        User user = authUtil.loggedInUser();
        return ResponseEntity.ok(cartService.getCart(user));
    }

    @PutMapping("/cart/products/{productId}/quantity/{operation}")
    public ResponseEntity<CartResponse> updateCartProduct(@PathVariable Long productId,
                                                          @PathVariable String operation) {
        int change = switch (operation) {
            case "add" -> 1;
            case "delete" -> -1;
            default -> throw new APIException("Operation must be 'add' or 'delete'");
        };
        User user = authUtil.loggedInUser();
        return ResponseEntity.ok(cartService.changeQuantity(productId, change, user));
    }

    @DeleteMapping("/carts/{cartId}/product/{productId}")
    public ResponseEntity<String> deleteProductFromCart(@PathVariable Long cartId,
                                                        @PathVariable Long productId) {
        User user = authUtil.loggedInUser();
        return ResponseEntity.ok(cartService.deleteProductFromCart(cartId, productId, user));
    }
}
