package com.ecommerce.entity;

import com.ecommerce.entity.enums.DeliveryStatus;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static com.ecommerce.entity.enums.DeliveryStatus.ACCEPTED;
import static com.ecommerce.entity.enums.DeliveryStatus.DELIVERED;
import static com.ecommerce.entity.enums.DeliveryStatus.OUT_FOR_DELIVERY;
import static com.ecommerce.entity.enums.DeliveryStatus.PICKED_UP;
import static org.assertj.core.api.Assertions.assertThat;

class DeliveryStatusTest {

    @Test
    void anAcceptedDeliveryMovesOneStepAtATime() {
        assertThat(nextOf(ACCEPTED)).containsExactly(PICKED_UP);
        assertThat(nextOf(PICKED_UP)).containsExactly(OUT_FOR_DELIVERY);
        assertThat(nextOf(OUT_FOR_DELIVERY)).containsExactly(DELIVERED);
    }

    @Test
    void availableAndFinishedDeliveriesCannotBeMovedByStatusUpdates() {
        assertThat(nextOf(DeliveryStatus.AVAILABLE)).isEmpty();
        assertThat(nextOf(DELIVERED)).isEmpty();
        assertThat(nextOf(DeliveryStatus.CANCELLED)).isEmpty();
    }

    private static DeliveryStatus[] nextOf(DeliveryStatus status) {
        return Arrays.stream(DeliveryStatus.values()).filter(status::canMoveTo).toArray(DeliveryStatus[]::new);
    }
}
