package com.ecommerce.service;

import com.ecommerce.dto.DeliveryDetailResponse;
import com.ecommerce.dto.DeliveryResponse;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.entity.Order;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.DeliveryStatus;

public interface DeliveryService {

    void createForPaidOrder(Order order);

    void closeForOrder(Order order);

    PageResponse<DeliveryResponse> getAvailableDeliveries(int pageNumber, int pageSize,
                                                          String sortBy, String sortOrder);

    PageResponse<DeliveryResponse> getPartnerDeliveries(User partner, int pageNumber, int pageSize,
                                                        String sortBy, String sortOrder);

    DeliveryDetailResponse getDeliveryDetails(Long deliveryId, User partner);

    DeliveryResponse accept(Long deliveryId, User partner);

    DeliveryResponse updateStatus(Long deliveryId, DeliveryStatus status, User partner);
}
