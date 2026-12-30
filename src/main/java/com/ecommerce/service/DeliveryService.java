package com.ecommerce.service;

import com.ecommerce.entity.Order;

public interface DeliveryService {

    void createForPaidOrder(Order order);

    void closeForOrder(Order order);
}
