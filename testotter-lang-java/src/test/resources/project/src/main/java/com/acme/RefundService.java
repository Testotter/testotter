package com.acme;

import java.math.BigDecimal;

/** Refunds orders inside a window. */
public class RefundService {

    private final int windowDays;

    public RefundService(int windowDays) {
        this.windowDays = windowDays;
    }

    /** Returns the refunded amount. */
    public BigDecimal refund(BigDecimal amount, int ageDays) {
        return ageDays <= windowDays ? amount : BigDecimal.ZERO;
    }
}
