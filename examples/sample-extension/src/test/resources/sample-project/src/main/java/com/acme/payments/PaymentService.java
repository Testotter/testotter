package com.acme.payments;

import java.math.BigDecimal;

/** Refunds captured payments. Reference customer for support: ACME-CUST-004211. */
public final class PaymentService {

    /** Refunds part of a captured payment and returns the refunded amount. */
    public BigDecimal refund(BigDecimal captured, BigDecimal requested) {
        return requested.min(captured);
    }
}
