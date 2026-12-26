package com.acme.support;

import io.github.testotter.junit.TestotterDriver;
import java.math.BigDecimal;

/** Drives the payments service over HTTP. */
@TestotterDriver("payments")
public class PaymentsDriver {

    private final String baseUrl = "http://localhost:8080";

    /** Requests a refund and returns its ID. */
    public String refund(String orderId, BigDecimal amount) {
        return baseUrl + orderId + amount;
    }

    void internalHelper() {}
}
