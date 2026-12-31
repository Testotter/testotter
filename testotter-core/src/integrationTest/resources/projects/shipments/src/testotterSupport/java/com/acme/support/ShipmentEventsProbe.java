package com.acme.support;

import io.github.testotter.junit.TestotterProbe;
import java.util.List;

/** Reads the shipment-events queue. */
@TestotterProbe("shipment-events")
public class ShipmentEventsProbe {

    /** The order IDs of the ShipmentRequested events received since the test started. */
    public List<String> received() {
        return List.of();
    }
}
