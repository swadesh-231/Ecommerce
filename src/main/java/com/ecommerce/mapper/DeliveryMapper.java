package com.ecommerce.mapper;

import com.ecommerce.dto.DeliveryDetailResponse;
import com.ecommerce.dto.DeliveryResponse;
import com.ecommerce.entity.Address;
import com.ecommerce.entity.Delivery;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Mapper(componentModel = "spring", uses = AddressMapper.class,
        injectionStrategy = InjectionStrategy.CONSTRUCTOR, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface DeliveryMapper {

    @Mapping(target = "orderId", source = "order.orderId")
    DeliveryResponse toResponse(Delivery delivery);

    @Mapping(target = "orderId", source = "order.orderId")
    @Mapping(target = "customerName", source = "order.user.userName")
    @Mapping(target = "address", source = "order.address")
    @Mapping(target = "navigationUrl", source = "order.address", qualifiedByName = "navigationUrl")
    DeliveryDetailResponse toDetailResponse(Delivery delivery);

    @Named("navigationUrl")
    default String navigationUrl(Address address) {
        String destination = address.getLatitude() != null && address.getLongitude() != null
                ? BigDecimal.valueOf(address.getLatitude()).toPlainString() + ","
                + BigDecimal.valueOf(address.getLongitude()).toPlainString()
                : String.join(", ", address.getBuildingName(), address.getStreet(), address.getCity(),
                address.getState(), address.getPincode(), address.getCountry());
        return "https://www.google.com/maps/dir/?api=1&destination="
                + URLEncoder.encode(destination, StandardCharsets.UTF_8);
    }
}
