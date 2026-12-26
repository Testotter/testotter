package com.acme.support;

import java.math.BigDecimal;

/** Test data for orders. */
public final class Orders {

    private Orders() {}

    /** An order amount. */
    public static BigDecimal amount(String text) {
        return new BigDecimal(text);
    }
}
