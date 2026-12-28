# Steering

## AssertJ assertions

Use AssertJ (`assertThat`) for all assertions.

# Class under test

```java
package com.acme;

import java.math.BigDecimal;

/**
 * Refunds orders paid inside the refund window.
 */
public class RefundService {
    /**
     * Creates a service with a refund window in days.
     */
    public RefundService(int windowDays);

    /**
     * Returns the refunded amount: all of it inside the window, nothing after.
     */
    public BigDecimal refund(BigDecimal amount, int ageDays);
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
```

# Existing test class

```java
package com.acme;

import static org.assertj.core.api.Assertions.assertThat;

import com.acme.support.Orders;
import io.github.testotter.junit.TestotterClause;
import io.github.testotter.junit.TestotterSpec;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@TestotterSpec("specs/refund.md")
class RefundSpecTest {

    private RefundService service;

    @BeforeEach
    void setUp() {
        service = new RefundService(30);
    }

    @Test
    @TestotterClause("REFUND-001")
    @DisplayName("REFUND-001 Full refund inside the window")
    void fullRefundInsideTheWindow() {
        assertThat(service.refund(Orders.amount("10.00"), 10)).isEqualByComparingTo("10.00");
    }

    @Test
    @TestotterClause("REFUND-002")
    @DisplayName("REFUND-002 No refund after the window")
    void noRefundAfterTheWindow() {
        assertThat(service.refund(Orders.amount("10.00"), 31)).isEqualByComparingTo(BigDecimal.ZERO);
    }
}
```

# Clauses to implement

Spec `specs/refund.md`. Steps are numbered from 0 within each clause.

## REFUND-001 Full refund inside the window

- [0] Given an order paid 10 days ago
- [1] When a refund of the full amount is requested
- [2] Then the full amount is refunded

Steps to assert (`assertedThenSteps`): 2

## REFUND-002 No refund after the window

- [0] Given an order paid 31 days ago
- [1] When a refund is requested
- [2] Then nothing is refunded

Steps to assert (`assertedThenSteps`): 2
