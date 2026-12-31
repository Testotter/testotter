package com.acme.support;

import io.github.testotter.junit.TestotterFixtures;

/** Known-good payments data of the test environment; not in the support index. */
@TestotterFixtures("payments-data")
public final class PaymentsData {

    /** A paid order that the payments service knows. */
    public static final String PAID_ORDER = System.getProperty("payments.order", "order-1");

    private PaymentsData() {}

    /** The ledger account of the shop. */
    public static String shopAccount() {
        return "acc-7";
    }
}
