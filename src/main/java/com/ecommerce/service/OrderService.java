package com.ecommerce.service;

import com.ecommerce.dto.OrderRequest;
import com.ecommerce.dto.OrderResponse;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.OrderStatus;

public interface OrderService {
    OrderResponse placeOrder(OrderRequest request, User user);

    PageResponse<OrderResponse> getAllOrders(int pageNumber, int pageSize, String sortBy, String sortOrder);

    PageResponse<OrderResponse> getUserOrders(User user, int pageNumber, int pageSize,
                                              String sortBy, String sortOrder);

    OrderResponse getOrder(Long orderId, User user);

    PageResponse<OrderResponse> getSellerOrders(User seller, int pageNumber, int pageSize,
                                                String sortBy, String sortOrder);

    OrderResponse updateStatus(Long orderId, OrderStatus status, User user);

    void cancelUnpaidOrder(Long orderId);
}
