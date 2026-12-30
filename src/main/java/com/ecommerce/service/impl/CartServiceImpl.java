package com.ecommerce.service.impl;

import com.ecommerce.dto.CartItemRequest;
import com.ecommerce.dto.CartResponse;
import com.ecommerce.entity.Cart;
import com.ecommerce.entity.CartItem;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.exception.APIException;
import com.ecommerce.exception.InsufficientStockException;
import com.ecommerce.exception.ResourceAlreadyExistsException;
import com.ecommerce.exception.ResourceNotFoundException;
import com.ecommerce.exception.UnauthorizedActionException;
import com.ecommerce.mapper.CartMapper;
import com.ecommerce.repository.CartRepository;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.service.CartService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CartServiceImpl implements CartService {
    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final CartMapper cartMapper;

    @Override
    @Transactional
    public CartResponse addProductToCart(Long productId, int quantity, User user) {
        Product product = findProduct(productId);
        requireStock(product, quantity);
        Cart cart = findOrCreateCart(user);
        if (findItem(cart, productId).isPresent()) {
            throw new ResourceAlreadyExistsException("Cart item", "productId", productId);
        }
        addItem(cart, product, quantity);
        return save(cart);
    }

    @Override
    @Transactional
    public CartResponse replaceCart(List<CartItemRequest> items, User user) {
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (CartItemRequest item : items) {
            if (quantities.put(item.productId(), item.quantity()) != null) {
                throw new APIException("Product is listed more than once, productId: " + item.productId());
            }
        }

        Cart cart = findOrCreateCart(user);
        List.copyOf(cart.getCartItems()).stream()
                .filter(item -> !quantities.containsKey(item.getProduct().getProductId()))
                .forEach(cart::removeCartItem);
        quantities.forEach((productId, quantity) -> {
            Product product = findProduct(productId);
            requireStock(product, quantity);
            findItem(cart, productId).ifPresentOrElse(
                    item -> update(item, product, quantity),
                    () -> addItem(cart, product, quantity));
        });
        return save(cart);
    }

    @Override
    public List<CartResponse> getAllCarts() {
        return cartRepository.findAll().stream()
                .map(cartMapper::toResponse)
                .toList();
    }

    @Override
    public CartResponse getCart(User user) {
        return cartRepository.findByUser(user)
                .map(cartMapper::toResponse)
                .orElseGet(() -> new CartResponse(null, BigDecimal.ZERO, List.of()));
    }

    @Override
    @Transactional
    public CartResponse changeQuantity(Long productId, int change, User user) {
        Cart cart = cartRepository.findByUser(user)
                .orElseThrow(() -> new ResourceNotFoundException("Cart", "userId", user.getUserId()));
        CartItem item = requireItem(cart, productId);

        int quantity = item.getQuantity() + change;
        if (quantity <= 0) {
            cart.removeCartItem(item);
        } else {
            Product product = item.getProduct();
            if (change > 0) {
                requireStock(product, quantity);
            }
            update(item, product, quantity);
        }
        return save(cart);
    }

    @Override
    @Transactional
    public String deleteProductFromCart(Long cartId, Long productId, User user) {
        Cart cart = cartRepository.findById(cartId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart", "cartId", cartId));
        if (!cart.getUser().equals(user) && !user.getRoles().contains(Role.ADMIN)) {
            throw new UnauthorizedActionException("update", "cart", cartId);
        }
        return removeProduct(cart, productId);
    }

    @Override
    @Transactional
    public String removeProductFromOwnCart(Long productId, User user) {
        Cart cart = cartRepository.findByUser(user)
                .orElseThrow(() -> new ResourceNotFoundException("Cart", "userId", user.getUserId()));
        return removeProduct(cart, productId);
    }

    private String removeProduct(Cart cart, Long productId) {
        cart.removeCartItem(requireItem(cart, productId));
        save(cart);
        return "Product removed from the cart with productId: " + productId;
    }

    private Cart findOrCreateCart(User user) {
        return cartRepository.findByUser(user)
                .orElseGet(() -> cartRepository.save(Cart.builder().user(user).build()));
    }

    private Product findProduct(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "productId", productId));
    }

    private Optional<CartItem> findItem(Cart cart, Long productId) {
        return cart.getCartItems().stream()
                .filter(item -> item.getProduct().getProductId().equals(productId))
                .findFirst();
    }

    private CartItem requireItem(Cart cart, Long productId) {
        return findItem(cart, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item", "productId", productId));
    }

    private void requireStock(Product product, int quantity) {
        if (quantity > product.getQuantity()) {
            throw new InsufficientStockException(product.getProductName(), quantity, product.getQuantity());
        }
    }

    private void addItem(Cart cart, Product product, int quantity) {
        CartItem item = CartItem.builder().product(product).build();
        update(item, product, quantity);
        cart.addCartItem(item);
    }

    private void update(CartItem item, Product product, int quantity) {
        item.setQuantity(quantity);
        item.setProductPrice(product.getSpecialPrice());
        item.setDiscount(product.getDiscount());
    }

    private CartResponse save(Cart cart) {
        cart.setTotalPrice(cart.getCartItems().stream()
                .map(item -> item.getProductPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        cartRepository.flush();
        return cartMapper.toResponse(cart);
    }
}
