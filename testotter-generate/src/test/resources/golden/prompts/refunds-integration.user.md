# Steering

## AssertJ assertions

Use AssertJ (`assertThat`) for all assertions.

# Driver, probes and fixtures

The API of the driver, then of each probe, then the full source of each fixtures class.

```java
package com.acme.support;

import com.acme.RefundService;
import io.github.testotter.junit.TestotterDriver;
import java.math.BigDecimal;

/**
 * Drives refunds.
 */
@TestotterDriver("refunds")
public final class RefundDriver {
    /**
     * The refund service behind the API.
     */
    public RefundService service();

    /**
     * Refunds an amount of an order paid some days ago; publishes a refund event.
     */
    public BigDecimal refund(String orderId, String amount, int days);
}

package com.acme.support;

import io.github.testotter.junit.TestotterProbe;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Reads the refund events.
 */
@TestotterProbe("refund-events")
public final class RefundEventsProbe {
    /**
     * The orders refunded so far.
     */
    public List<String> refundedOrders();
}

package com.acme.support;

import io.github.testotter.junit.TestotterFixtures;

/** Known-good refund data of the test environment. */
@TestotterFixtures("refund-data")
public final class RefundData {

  /** A paid order. */
  public static final String PAID_ORDER = "order-42";

  private RefundData() {}
}
```

# Support code

```java
package com.acme.support;

import java.math.BigDecimal;

/**
 * Test data for orders.
 */
public final class Orders {
    /**
     * An order amount.
     */
    public static BigDecimal amount(String text);
}

package com.acme.support;

import com.acme.RefundService;
import io.github.testotter.junit.TestotterDriver;
import java.math.BigDecimal;

/**
 * Drives refunds.
 */
@TestotterDriver("refunds")
public final class RefundDriver {
    /**
     * The refund service behind the API.
     */
    public RefundService service();

    /**
     * Refunds an amount of an order paid some days ago; publishes a refund event.
     */
    public BigDecimal refund(String orderId, String amount, int days);
}

package com.acme.support;

import io.github.testotter.junit.TestotterProbe;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Reads the refund events.
 */
@TestotterProbe("refund-events")
public final class RefundEventsProbe {
    /**
     * The orders refunded so far.
     */
    public List<String> refundedOrders();
}
```

# Existing test class

None: create the class.

# Clauses to implement

Spec `specs/refund.md`. Steps are numbered from 0 within each clause.

## REFUND-001 Full refund inside the window

- [0] Given an order paid 10 days ago
- [1] When a refund of the full amount is requested
- [2] Then the full amount is refunded

Steps to assert (`assertedThenSteps`): 2
Test method: `fullRefundInsideTheWindow`

## REFUND-002 No refund after the window

- [0] Given an order paid 31 days ago
- [1] When a refund is requested
- [2] Then nothing is refunded

Steps to assert (`assertedThenSteps`): 2
Test method: `noRefundAfterTheWindow`
