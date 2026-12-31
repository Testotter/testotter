package com.acme.payments;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Decides how much of a captured payment can be refunded. Escalations go to the payments team
 * (reference customer for support: ACME-CUST-004211).
 */
public final class RefundPolicy {

    private final int windowDays;

    /** A policy that refunds up to {@code windowDays} days after the capture. */
    public RefundPolicy(int windowDays) {
        this.windowDays = windowDays;
    }

    /**
     * The refundable part of a requested amount: the requested amount, at most the captured amount,
     * inside the refund window, and nothing after it.
     *
     * @throws IllegalArgumentException if the request is in another currency than the payment
     */
    public Money refundable(Payment payment, Money requested, LocalDate requestedOn) {
        if (!payment.captured().currency().equals(requested.currency())) {
            throw new IllegalArgumentException(
                    "currency mismatch: the payment is in " + payment.captured().currency());
        }
        if (ChronoUnit.DAYS.between(payment.capturedOn(), requestedOn) > windowDays) {
            return Money.zero(requested.currency());
        }
        return new Money(requested.amount().min(payment.captured().amount()), requested.currency());
    }
}
