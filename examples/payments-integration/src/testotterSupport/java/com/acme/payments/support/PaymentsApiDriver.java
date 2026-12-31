package com.acme.payments.support;

import com.acme.payments.Capture;
import com.acme.payments.PaymentService;
import io.github.testotter.junit.TestotterDriver;
import java.math.BigDecimal;

/** Acts on the payments service, connected to the test environment's queue. */
@TestotterDriver("payments-api")
public class PaymentsApiDriver {

    private final PaymentService service;

    /** A driver for the shared test environment. */
    public PaymentsApiDriver() {
        final PaymentsEnvironment environment = PaymentsEnvironment.shared();
        service = new PaymentService(environment.sqs(), environment.queueUrl());
    }

    /** Captures a payment of an amount such as {@code "25.00"} in a currency such as {@code "EUR"}. */
    public Capture capture(String customerId, String amount, String currency) {
        return service.capture(customerId, new BigDecimal(amount), currency);
    }
}
