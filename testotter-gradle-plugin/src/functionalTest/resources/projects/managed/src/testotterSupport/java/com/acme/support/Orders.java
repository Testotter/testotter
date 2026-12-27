package com.acme.support;

import com.acme.Refunds;
import io.github.testotter.junit.TestotterDriver;

/** Developer-owned support code: sees the main sources and testotter-junit. */
@TestotterDriver("refunds")
public final class Orders {

  private Orders() {}

  /** Refunds an order bought some days ago. */
  public static long refundAfter(final long paidCents, final int days) {
    return Refunds.refund(paidCents, days);
  }
}
