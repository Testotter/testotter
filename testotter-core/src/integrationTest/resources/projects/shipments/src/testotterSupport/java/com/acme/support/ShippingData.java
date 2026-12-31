package com.acme.support;

import io.github.testotter.junit.TestotterFixtures;

/** Known-good shipping data of the test environment. */
@TestotterFixtures("shipping-data")
public final class ShippingData {

    /** A paid order that the shipments service knows. */
    public static final String PAID_ORDER = System.getProperty("shipping.order", "order-1");

    private ShippingData() {}
}
