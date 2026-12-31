package com.acme.payments.support;

import io.github.testotter.junit.TestotterFixtures;

/** Known-good data of the test environment. */
@TestotterFixtures("payment-data")
public final class PaymentData {

    /** A customer the payments service knows; the system property payments.customer overrides it. */
    public static final String CUSTOMER = System.getProperty("payments.customer", "customer-1001");

    private PaymentData() {}
}
