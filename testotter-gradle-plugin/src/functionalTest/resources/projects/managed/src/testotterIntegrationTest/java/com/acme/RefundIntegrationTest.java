package com.acme;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.acme.support.Orders;
import org.junit.jupiter.api.Test;

/** A managed integration test. */
class RefundIntegrationTest {

  @Test
  void noRefundAfterTheWindow() {
    assertEquals(0, Orders.refundAfter(1000, 31));
  }
}
