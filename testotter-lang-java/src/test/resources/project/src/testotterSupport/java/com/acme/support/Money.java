package com.acme.support;

import java.math.BigDecimal;

/** Money helpers; only the public static methods are indexed. */
public final class Money {

    public static final BigDecimal ZERO = BigDecimal.ZERO;

    private Money() {}

    /** Parses an amount. */
    public static BigDecimal of(String text) {
        return new BigDecimal(text);
    }

    public BigDecimal notStatic() {
        return ZERO;
    }

    static BigDecimal notPublic() {
        return ZERO;
    }
}
