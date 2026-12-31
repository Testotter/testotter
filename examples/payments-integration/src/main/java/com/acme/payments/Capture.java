package com.acme.payments;

import java.util.Optional;

/**
 * The outcome of a capture request.
 *
 * @param accepted whether the payment was captured
 * @param paymentId the ID of the captured payment; empty if declined
 * @param declineReason why the payment was declined; empty if accepted
 */
public record Capture(boolean accepted, Optional<String> paymentId, Optional<String> declineReason) {

    /** An accepted capture. */
    public static Capture accepted(String paymentId) {
        return new Capture(true, Optional.of(paymentId), Optional.empty());
    }

    /** A declined capture. */
    public static Capture declined(String reason) {
        return new Capture(false, Optional.empty(), Optional.of(reason));
    }
}
