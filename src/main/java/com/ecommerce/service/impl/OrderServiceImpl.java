package com.ecommerce.service.impl;

import com.ecommerce.dto.OrderItemResponse;
import com.ecommerce.dto.OrderRequest;
import com.ecommerce.dto.OrderResponse;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.entity.Address;
import com.ecommerce.entity.Cart;
import com.ecommerce.entity.CartItem;
import com.ecommerce.entity.Order;
import com.ecommerce.entity.OrderItem;
import com.ecommerce.entity.Payment;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.OrderStatus;
import com.ecommerce.entity.enums.PaymentMode;
import com.ecommerce.entity.enums.PaymentStatus;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.exception.EmptyCartException;
import com.ecommerce.exception.InsufficientStockException;
import com.ecommerce.exception.InvalidOrderStatusException;
import com.ecommerce.exception.ResourceNotFoundException;
import com.ecommerce.exception.UnauthorizedActionException;
import com.ecommerce.lib.PageRequests;
import com.ecommerce.mapper.OrderMapper;
import com.ecommerce.repository.AddressRepository;
import com.ecommerce.repository.CartRepository;
import com.ecommerce.repository.OrderItemRepository;
import com.ecommerce.repository.OrderRepository;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.service.DeliveryService;
import com.ecommerce.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderServiceImpl implements OrderService {
    private static final Set<String> SORTABLE_FIELDS = Set.of("orderId", "orderDate", "totalAmount", "orderStatus");

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final AddressRepository addressRepository;
    private final OrderMapper orderMapper;
    private final DeliveryService deliveryService;

    @Override
    @Transactional
    public OrderResponse placeOrder(OrderRequest request, User user) {
        Address address = findOwnAddress(request.addressId(), user);
        Cart cart = cartRepository.findWithLockByUser(user)
                .orElseThrow(() -> new EmptyCartException("userId", user.getUserId()));
        if (cart.getCartItems().isEmpty()) {
            throw new EmptyCartException("cartId", cart.getCartId());
        }

        Order order = Order.builder()
                .user(user)
                .email(user.getEmail())
                .address(address)
                .orderDate(LocalDate.now())
                .orderStatus(request.paymentMethod() == PaymentMode.CASH_ON_DELIVERY
                        ? OrderStatus.ACCEPTED
                        : OrderStatus.PENDING)
                .totalAmount(BigDecimal.ZERO)
                .build();
        order.attachPayment(Payment.builder()
                .paymentMethod(request.paymentMethod())
                .paymentStatus(PaymentStatus.PENDING)
                .build());

        Map<Long, Product> products = lockProducts(cart.getCartItems().stream()
                .map(item -> item.getProduct().getProductId())
                .toList());
        for (CartItem item : cart.getCartItems()) {
            Product product = products.get(item.getProduct().getProductId());
            if (item.getQuantity() > product.getQuantity()) {
                throw new InsufficientStockException(
                        product.getProductName(), item.getQuantity(), product.getQuantity());
            }
            product.setQuantity(product.getQuantity() - item.getQuantity());

            order.addOrderItem(OrderItem.builder()
                    .product(product)
                    .quantity(item.getQuantity())
                    .discount(item.getDiscount())
                    .orderedProductPrice(item.getProductPrice())
                    .build());
            order.setTotalAmount(order.getTotalAmount()
                    .add(item.getProductPrice().multiply(BigDecimal.valueOf(item.getQuantity()))));
        }
        Order savedOrder = orderRepository.save(order);

        List.copyOf(cart.getCartItems()).forEach(cart::removeCartItem);
        cart.setTotalPrice(BigDecimal.ZERO);
        orderRepository.flush();
        return orderMapper.toResponse(savedOrder);
    }

    @Override
    public PageResponse<OrderResponse> getAllOrders(int pageNumber, int pageSize, String sortBy, String sortOrder) {
        PageRequest pageRequest = pageRequest(pageNumber, pageSize, sortBy, sortOrder);
        return PageResponse.of(orderRepository.findAll(pageRequest).map(orderMapper::toResponse));
    }

    @Override
    public PageResponse<OrderResponse> getUserOrders(User user, int pageNumber, int pageSize,
                                                     String sortBy, String sortOrder) {
        PageRequest pageRequest = pageRequest(pageNumber, pageSize, sortBy, sortOrder);
        return PageResponse.of(orderRepository.findByUser(user, pageRequest).map(orderMapper::toResponse));
    }

    @Override
    public OrderResponse getOrder(Long orderId, User user) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "orderId", orderId));
        if (!order.getUser().equals(user) && !user.getRoles().contains(Role.ADMIN)) {
            throw new UnauthorizedActionException("view", "order", orderId);
        }
        return orderMapper.toResponse(order);
    }

    @Override
    public PageResponse<OrderResponse> getSellerOrders(User seller, int pageNumber, int pageSize,
                                                       String sortBy, String sortOrder) {
        PageRequest pageRequest = pageRequest(pageNumber, pageSize, sortBy, sortOrder);
        return PageResponse.of(orderRepository.findBySeller(seller, pageRequest)
                .map(order -> toSellerResponse(order, seller)));
    }

    @Override
    @Transactional
    public OrderResponse updateStatus(Long orderId, OrderStatus status, User user) {
        Order order = orderRepository.findWithLockByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "orderId", orderId));
        if (!user.getRoles().contains(Role.ADMIN)
                && orderItemRepository.existsByOrderAndProductUserNot(order, user)) {
            throw new UnauthorizedActionException("update", "order", orderId);
        }
        if (!order.getOrderStatus().canMoveTo(status)) {
            throw new InvalidOrderStatusException(orderId, order.getOrderStatus().name(), status.name());
        }

        if (status == OrderStatus.CANCELLED) {
            restock(order);
        }
        order.setOrderStatus(status);
        updatePaymentStatus(order.getPayment(), status);
        if (status == OrderStatus.CANCELLED || status == OrderStatus.DELIVERED) {
            deliveryService.closeForOrder(order);
        }
        return orderMapper.toResponse(order);
    }

    @Override
    @Transactional
    public void cancelUnpaidOrder(Long orderId) {
        Order order = orderRepository.findWithLockByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "orderId", orderId));
        if (order.getOrderStatus() != OrderStatus.PENDING) {
            return;
        }
        restock(order);
        order.setOrderStatus(OrderStatus.CANCELLED);
        updatePaymentStatus(order.getPayment(), OrderStatus.CANCELLED);
    }

    private Address findOwnAddress(Long addressId, User user) {
        Address address = addressRepository.findById(addressId)
                .orElseThrow(() -> new ResourceNotFoundException("Address", "addressId", addressId));
        if (!address.getUser().equals(user)) {
            throw new UnauthorizedActionException("use", "address", addressId);
        }
        return address;
    }

    private Map<Long, Product> lockProducts(List<Long> productIds) {
        return productRepository.findAllForUpdate(productIds).stream()
                .collect(Collectors.toMap(Product::getProductId, Function.identity()));
    }

    private void restock(Order order) {
        Map<Long, Product> products = lockProducts(order.getOrderItems().stream()
                .map(item -> item.getProduct().getProductId())
                .toList());
        order.getOrderItems().forEach(item -> {
            Product product = products.get(item.getProduct().getProductId());
            product.setQuantity(product.getQuantity() + item.getQuantity());
        });
    }

    private void updatePaymentStatus(Payment payment, OrderStatus status) {
        if (payment == null) {
            return;
        }
        if (status == OrderStatus.DELIVERED) {
            payment.setPaymentStatus(PaymentStatus.SUCCESS);
        } else if (status == OrderStatus.CANCELLED && payment.getPaymentStatus() != PaymentStatus.SUCCESS) {
            payment.setPaymentStatus(PaymentStatus.FAILED);
        }
    }

    private OrderResponse toSellerResponse(Order order, User seller) {
        List<OrderItem> ownItems = order.getOrderItems().stream()
                .filter(item -> item.getProduct().getUser().equals(seller))
                .toList();
        List<OrderItemResponse> items = ownItems.stream()
                .map(orderMapper::toItemResponse)
                .toList();
        BigDecimal amount = ownItems.stream()
                .map(item -> item.getOrderedProductPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        OrderResponse response = orderMapper.toResponse(order);
        return new OrderResponse(response.orderId(), response.email(), items, response.orderDate(),
                response.payment(), amount, response.orderStatus(), response.addressId(),
                response.shippingAddress());
    }

    private PageRequest pageRequest(int pageNumber, int pageSize, String sortBy, String sortOrder) {
        return PageRequests.of(pageNumber, pageSize, sortBy, sortOrder, SORTABLE_FIELDS);
    }
}
