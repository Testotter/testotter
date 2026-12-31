package com.acme.support;

import io.github.testotter.junit.TestotterFixtures;

/** Known-good billing data; no spec uses it. */
@TestotterFixtures("billing-data")
public final class BillingData {

    /** An invoice that the billing service knows. */
    public static final String OPEN_INVOICE = "invoice-1";

    private BillingData() {}
}
