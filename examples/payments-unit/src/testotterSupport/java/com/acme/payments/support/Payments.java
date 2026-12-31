package com.acme.payments.support;

import com.acme.payments.Money;
import com.acme.payments.Payment;
import java.time.LocalDate;

/** Test data for payments, shared by the managed tests. */
public final class Payments {

    private Payments() {}

    /** A payment of an amount in euros, captured on a day, such as {@code "2026-12-01"}. */
    public static Payment capturedEur(String amount, String capturedOn) {
        return new Payment("pay-1", Money.of(amount, "EUR"), LocalDate.parse(capturedOn));
    }
}
