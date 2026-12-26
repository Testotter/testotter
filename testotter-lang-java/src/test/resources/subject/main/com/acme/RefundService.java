package com.acme;

import java.time.Clock;
import java.util.List;

/**
 * Issues refunds for captured payments.
 *
 * <p>Refunds are allowed for 30 days.
 */
@Deprecated(since = "2")
public class RefundService<T extends Payment> extends BaseService implements AutoCloseable {

    /** Days a refund stays possible. */
    public static final int WINDOW_DAYS = 30;

    protected final Clock clock;

    private final List<String> audit = new java.util.ArrayList<>();

    int packageCounter;

    static {
        System.setProperty("x", "y");
    }

    /**
     * Creates the service.
     *
     * @param clock the clock
     */
    public RefundService(Clock clock) {
        this.clock = clock; // keep it
    }

    RefundService() {
        this(Clock.systemUTC());
    }

    /**
     * Refunds part of a payment.
     *
     * @param payment the payment
     * @param amount the amount
     * @return the refund
     * @throws IllegalStateException after 30 days
     */
    public <R extends Refund> R refund(final T payment, @Positive long amount) throws IllegalStateException {
        if (amount <= 0) {
            throw new IllegalArgumentException();
        }
        return null;
    }

    protected abstract void hook();

    private void log(String message) {
        audit.add(message);
    }

    @Override
    public void close() {
    }

    /** A refund window. */
    public static final class Window {
        /** Start day. */
        public int start() {
            return 0;
        }

        private int secret() {
            return 1;
        }
    }

    private static class Hidden {
    }
}
