package com.ecommerce.service;

import com.ecommerce.constants.AppConstants;
import com.ecommerce.dto.DeliveryResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class DeliveryNotifier {
    private final SimpMessagingTemplate messagingTemplate;

    @TransactionalEventListener
    public void notifyPartners(DeliveryResponse delivery) {
        try {
            messagingTemplate.convertAndSend(AppConstants.DELIVERY_TOPIC, delivery);
        } catch (MessagingException e) {
            log.error("Could not notify partners about delivery {}", delivery.deliveryId(), e);
        }
    }
}
