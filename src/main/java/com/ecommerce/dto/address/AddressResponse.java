package com.ecommerce.dto.address;

public record AddressResponse(Long addressId, String street, String buildingName, String city, String state,
                              String country, String pincode) {
}
