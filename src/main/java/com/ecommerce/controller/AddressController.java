package com.ecommerce.controller;

import com.ecommerce.dto.AddressRequest;
import com.ecommerce.dto.AddressResponse;
import com.ecommerce.entity.User;
import com.ecommerce.lib.AuthUtil;
import com.ecommerce.service.AddressService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import org.springframework.web.bind.annotation.RequestMapping;

@RestController
@RequiredArgsConstructor
@RequestMapping("/addresses")
public class AddressController {
    private final AuthUtil authUtil;
    private final AddressService addressService;

    @PostMapping
    public ResponseEntity<AddressResponse> createAddress(@Valid @RequestBody AddressRequest request) {
        User user = authUtil.loggedInUser();
        return new ResponseEntity<>(addressService.createAddress(request, user), HttpStatus.CREATED);
    }

    @GetMapping("/{addressId}")
    public ResponseEntity<AddressResponse> getAddress(@PathVariable Long addressId) {
        User user = authUtil.loggedInUser();
        return ResponseEntity.ok(addressService.getAddressById(addressId, user));
    }

    @GetMapping
    public ResponseEntity<List<AddressResponse>> getAddresses() {
        User user = authUtil.loggedInUser();
        return ResponseEntity.ok(addressService.getUserAddresses(user));
    }

    @PutMapping("/{addressId}")
    public ResponseEntity<AddressResponse> updateAddress(@PathVariable Long addressId,
                                                         @Valid @RequestBody AddressRequest request) {
        User user = authUtil.loggedInUser();
        return ResponseEntity.ok(addressService.updateAddress(addressId, request, user));
    }

    @DeleteMapping("/{addressId}")
    public ResponseEntity<String> deleteAddress(@PathVariable Long addressId) {
        User user = authUtil.loggedInUser();
        return ResponseEntity.ok(addressService.deleteAddress(addressId, user));
    }
}
