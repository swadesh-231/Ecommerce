package com.ecommerce.controller;

import com.ecommerce.dto.CartItemRequest;
import com.ecommerce.dto.CartResponse;
import com.ecommerce.entity.User;
import com.ecommerce.exception.InvalidRequestParameterException;
import com.ecommerce.lib.AuthUtil;
import com.ecommerce.service.CartService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequiredArgsConstructor
@RequestMapping("/cart")
public class CartController {
    private final AuthUtil authUtil;
    private final CartService cartService;

    @GetMapping
    public ResponseEntity<CartResponse> getCart() {
        User user = authUtil.loggedInUser();
        return ResponseEntity.ok(cartService.getCart(user));
    }

    @PutMapping
    public ResponseEntity<String> replaceCart(@RequestBody List<@NotNull @Valid CartItemRequest> items) {
        User user = authUtil.loggedInUser();
        cartService.replaceCart(items, user);
        return ResponseEntity.ok("Cart created/updated with the new items successfully");
    }

    @PostMapping("/items")
    public ResponseEntity<CartResponse> addItem(@Valid @RequestBody CartItemRequest request) {
        User user = authUtil.loggedInUser();
        return new ResponseEntity<>(
                cartService.addProductToCart(request.productId(), request.quantity(), user), HttpStatus.CREATED);
    }

    @PutMapping("/items/{productId}")
    public ResponseEntity<CartResponse> updateItemQuantity(@PathVariable Long productId,
                                                           @RequestParam String operation) {
        int change = switch (operation) {
            case "add" -> 1;
            case "delete" -> -1;
            default -> throw new InvalidRequestParameterException(
                    "operation", operation, "it must be 'add' or 'delete'");
        };
        User user = authUtil.loggedInUser();
        return ResponseEntity.ok(cartService.changeQuantity(productId, change, user));
    }

    @DeleteMapping("/items/{productId}")
    public ResponseEntity<String> removeItem(@PathVariable Long productId) {
        User user = authUtil.loggedInUser();
        return ResponseEntity.ok(cartService.removeProductFromOwnCart(productId, user));
    }
}
