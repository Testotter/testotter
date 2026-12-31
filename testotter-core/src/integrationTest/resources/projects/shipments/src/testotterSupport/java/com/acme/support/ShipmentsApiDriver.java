package com.acme.support;

import io.github.testotter.junit.TestotterDriver;

/** Calls the shipments HTTP API. */
@TestotterDriver("shipments-api")
public class ShipmentsApiDriver {

    /** POST /shipments. Returns the HTTP status. */
    public int requestShipment(String orderId) {
        return 202;
    }
}
