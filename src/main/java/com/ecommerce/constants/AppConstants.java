package com.ecommerce.constants;

import java.time.Duration;

public class AppConstants {
    public static final Duration UNPAID_ORDER_TIMEOUT = Duration.ofMinutes(15);
    public static final String PAYMENT_CURRENCY = "INR";
    public static final String REFRESH_TOKEN_COOKIE = "refreshToken";
    public static final String PAGE_NUMBER = "0";
    public static final String PAGE_SIZE = "10";
    public static final String SORT_CATEGORIES_BY = "categoryId";
    public static final String SORT_PRODUCTS_BY = "productId";
    public static final String SORT_DIR = "asc";
    public static final String SORT_ORDERS_BY = "totalAmount";
    public static final String SORT_MY_ORDERS_BY = "orderId";
    public static final String SORT_MY_ORDERS_DIR = "desc";
    public static final String SORT_USERS_BY = "userId";
    public static final String SORT_DELIVERIES_BY = "deliveryId";
    public static final String SORT_MY_DELIVERIES_DIR = "desc";
    public static final String DELIVERY_TOPIC = "/topic/deliveries/available";
}