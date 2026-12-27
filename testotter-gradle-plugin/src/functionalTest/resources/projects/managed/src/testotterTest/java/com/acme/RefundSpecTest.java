package com.acme;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.acme.support.Orders;
import io.github.testotter.junit.TestotterPending;
import org.junit.jupiter.api.Test;

/** A managed unit test: sees the support and main sources. */
class RefundSpecTest {

  @Test
  void fullRefundInsideTheWindow() {
    assertEquals(1000, Orders.refundAfter(1000, 10));
    assertEquals(1000, Refunds.refund(1000, 30));
  }

  @Test
  @TestotterPending(ticket = "ACME-1", until = "2099-12-31")
  void partialRefundIsNotImplementedYet() {
    assertEquals(500, Orders.refundAfter(1000, 40));
  }
}
