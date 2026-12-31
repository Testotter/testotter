package com.acme.payments;

import java.time.LocalDate;

/**
 * A captured card payment.
 *
 * @param id the payment ID
 * @param captured the captured amount
 * @param capturedOn the day of the capture
 */
public record Payment(String id, Money captured, LocalDate capturedOn) {}
