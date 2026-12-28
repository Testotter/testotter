package com.acme;

import java.math.BigDecimal;

/** Refunds orders paid inside the refund window. */
public class RefundService {

    private final int windowDays;

    /** Creates a service with a refund window in days. */
    public RefundService(int windowDays) {
        this.windowDays = windowDays;
    }

    /** Returns the refunded amount: all of it inside the window, nothing after. */
    public BigDecimal refund(BigDecimal amount, int ageDays) {
        return ageDays <= windowDays ? amount : BigDecimal.ZERO;
    }
}
