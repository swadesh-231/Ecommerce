package com.ecommerce.service;

import com.ecommerce.dto.AddressRequest;
import com.ecommerce.dto.AddressResponse;
import com.ecommerce.entity.User;

import java.util.List;

public interface AddressService {
    AddressResponse createAddress(AddressRequest request, User user);

    List<AddressResponse> getAddresses();

    AddressResponse getAddressById(Long addressId, User user);

    List<AddressResponse> getUserAddresses(User user);

    AddressResponse updateAddress(Long addressId, AddressRequest request, User user);

    String deleteAddress(Long addressId, User user);
}
