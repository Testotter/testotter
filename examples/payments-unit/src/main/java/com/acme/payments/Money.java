package com.acme.payments;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * An amount of money in a currency.
 *
 * @param amount the amount, never negative
 * @param currency the ISO 4217 currency code, such as {@code EUR}
 */
public record Money(BigDecimal amount, String currency) {

    /** Rejects a negative amount. */
    public Money {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(currency, "currency");
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("negative amount " + amount);
        }
    }

    /** Parses an amount such as {@code "100.00"}. */
    public static Money of(String amount, String currency) {
        return new Money(new BigDecimal(amount), currency);
    }

    /** No money in a currency. */
    public static Money zero(String currency) {
        return new Money(BigDecimal.ZERO, currency);
    }
}
