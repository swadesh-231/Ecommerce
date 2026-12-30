package com.ecommerce.service.impl;

import com.ecommerce.dto.AddressRequest;
import com.ecommerce.dto.AddressResponse;
import com.ecommerce.entity.Address;
import com.ecommerce.entity.User;
import com.ecommerce.entity.enums.Role;
import com.ecommerce.exception.ResourceInUseException;
import com.ecommerce.exception.ResourceNotFoundException;
import com.ecommerce.exception.UnauthorizedActionException;
import com.ecommerce.mapper.AddressMapper;
import com.ecommerce.repository.AddressRepository;
import com.ecommerce.repository.OrderRepository;
import com.ecommerce.service.AddressService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AddressServiceImpl implements AddressService {
    private final AddressRepository addressRepository;
    private final AddressMapper addressMapper;
    private final OrderRepository orderRepository;

    @Override
    @Transactional
    public AddressResponse createAddress(AddressRequest request, User user) {
        Address address = addressMapper.toEntity(request);
        address.setUser(user);
        return addressMapper.toResponse(addressRepository.save(address));
    }

    @Override
    public List<AddressResponse> getAddresses() {
        return addressRepository.findAll().stream()
                .map(addressMapper::toResponse)
                .toList();
    }

    @Override
    public AddressResponse getAddressById(Long addressId, User user) {
        return addressMapper.toResponse(findAccessibleAddress(addressId, user, "view"));
    }

    @Override
    public List<AddressResponse> getUserAddresses(User user) {
        return addressRepository.findByUser(user).stream()
                .map(addressMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public AddressResponse updateAddress(Long addressId, AddressRequest request, User user) {
        Address address = findAccessibleAddress(addressId, user, "update");
        addressMapper.updateEntity(request, address);
        return addressMapper.toResponse(address);
    }

    @Override
    @Transactional
    public String deleteAddress(Long addressId, User user) {
        Address address = findAccessibleAddress(addressId, user, "delete");
        if (orderRepository.existsByAddress(address)) {
            throw new ResourceInUseException("Address", "addressId", addressId, "an order");
        }
        addressRepository.delete(address);
        return "Address deleted successfully with addressId: " + addressId;
    }

    private Address findAccessibleAddress(Long addressId, User user, String action) {
        Address address = addressRepository.findById(addressId)
                .orElseThrow(() -> new ResourceNotFoundException("Address", "addressId", addressId));
        if (!address.getUser().equals(user) && !user.getRoles().contains(Role.ADMIN)) {
            throw new UnauthorizedActionException(action, "address", addressId);
        }
        return address;
    }
}
