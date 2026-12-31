package com.acme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.acme.support.ShipmentEventsProbe;
import com.acme.support.ShipmentsApiDriver;
import com.acme.support.ShippingData;
import io.github.testotter.junit.TestotterClause;
import io.github.testotter.junit.TestotterSpec;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@TestotterSpec("specs/shipment.md")
class ShipmentSpecTest {

    private final ShipmentsApiDriver api = new ShipmentsApiDriver();
    private final ShipmentEventsProbe events = new ShipmentEventsProbe();

    @Test
    @TestotterClause("SHIP-001")
    @DisplayName("SHIP-001 A requested shipment publishes an event")
    void aRequestedShipmentPublishesAnEvent() {
        final String order = ShippingData.PAID_ORDER;
        assertThat(api.requestShipment(order)).isEqualTo(202);
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(events.received()).contains(order));
    }
}
