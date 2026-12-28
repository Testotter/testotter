package com.example;

/** Refunds orders paid inside the refund window. */
public class RefundService {

    private final int windowDays;

    /** Creates a service with a refund window in days. */
    public RefundService(int windowDays) {
        this.windowDays = windowDays;
    }

    /** Returns the refunded amount in cents: all of it inside the window, nothing after. */
    public long refund(long amountCents, int ageDays) {
        return ageDays <= windowDays ? amountCents : 0;
    }
}
