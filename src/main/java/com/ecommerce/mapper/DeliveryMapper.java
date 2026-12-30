package com.ecommerce.mapper;

import com.ecommerce.dto.DeliveryResponse;
import com.ecommerce.entity.Delivery;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface DeliveryMapper {

    @Mapping(target = "orderId", source = "order.orderId")
    DeliveryResponse toResponse(Delivery delivery);
}
