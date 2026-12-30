package com.ecommerce.controller;

import com.ecommerce.constants.AppConstants;
import com.ecommerce.dto.DeliveryDetailResponse;
import com.ecommerce.dto.DeliveryResponse;
import com.ecommerce.dto.DeliveryStatusUpdateRequest;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.entity.User;
import com.ecommerce.lib.AuthUtil;
import com.ecommerce.service.DeliveryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/delivery-partner/deliveries")
@RequiredArgsConstructor
public class DeliveryPartnerController {
    private final AuthUtil authUtil;
    private final DeliveryService deliveryService;

    @GetMapping("/available")
    public ResponseEntity<PageResponse<DeliveryResponse>> getAvailableDeliveries(
            @RequestParam(defaultValue = AppConstants.PAGE_NUMBER) int pageNumber,
            @RequestParam(defaultValue = AppConstants.PAGE_SIZE) int pageSize,
            @RequestParam(defaultValue = AppConstants.SORT_DELIVERIES_BY) String sortBy,
            @RequestParam(defaultValue = AppConstants.SORT_DIR) String sortOrder) {
        return ResponseEntity.ok(deliveryService.getAvailableDeliveries(pageNumber, pageSize, sortBy, sortOrder));
    }

    @GetMapping
    public ResponseEntity<PageResponse<DeliveryResponse>> getMyDeliveries(
            @RequestParam(defaultValue = AppConstants.PAGE_NUMBER) int pageNumber,
            @RequestParam(defaultValue = AppConstants.PAGE_SIZE) int pageSize,
            @RequestParam(defaultValue = AppConstants.SORT_DELIVERIES_BY) String sortBy,
            @RequestParam(defaultValue = AppConstants.SORT_MY_DELIVERIES_DIR) String sortOrder) {
        User partner = authUtil.loggedInUser();
        return ResponseEntity.ok(
                deliveryService.getPartnerDeliveries(partner, pageNumber, pageSize, sortBy, sortOrder));
    }

    @GetMapping("/{deliveryId}")
    public ResponseEntity<DeliveryDetailResponse> getDelivery(@PathVariable Long deliveryId) {
        User partner = authUtil.loggedInUser();
        return ResponseEntity.ok(deliveryService.getDeliveryDetails(deliveryId, partner));
    }

    @PostMapping("/{deliveryId}/accept")
    public ResponseEntity<DeliveryResponse> acceptDelivery(@PathVariable Long deliveryId) {
        User partner = authUtil.loggedInUser();
        return ResponseEntity.ok(deliveryService.accept(deliveryId, partner));
    }

    @PutMapping("/{deliveryId}/status")
    public ResponseEntity<DeliveryResponse> updateStatus(@PathVariable Long deliveryId,
                                                         @Valid @RequestBody DeliveryStatusUpdateRequest request) {
        User partner = authUtil.loggedInUser();
        return ResponseEntity.ok(deliveryService.updateStatus(deliveryId, request.status(), partner));
    }
}
