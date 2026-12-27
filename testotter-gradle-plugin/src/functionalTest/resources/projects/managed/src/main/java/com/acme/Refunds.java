package com.acme;

/** Main code: the refund rules. */
public final class Refunds {

  private Refunds() {}

  /** Returns the refunded amount in cents. */
  public static long refund(final long paidCents, final int daysSincePurchase) {
    return daysSincePurchase <= 30 ? paidCents : 0;
  }
}
