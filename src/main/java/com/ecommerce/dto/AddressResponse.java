package com.ecommerce.dto;

public record AddressResponse(Long addressId, String street, String buildingName, String city, String state,
                              String country, String pincode,
                              Double latitude, Double longitude) {
}
