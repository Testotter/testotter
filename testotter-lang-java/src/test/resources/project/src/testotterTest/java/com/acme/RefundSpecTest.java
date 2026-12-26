package com.acme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.acme.support.Money;
import io.github.testotter.junit.TestotterClause;
import io.github.testotter.junit.TestotterSpec;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Managed test class of specs/refund.md. */
@TestotterSpec("specs/refund.md")
@DisplayName("Refunds")
class RefundSpecTest {

    private RefundService service;

    private final List<String> log = new java.util.ArrayList<>();

    @BeforeEach
    void setUp() {
        service = new RefundService(30);
    }

    /** REFUND-001: full refund inside the window. */
    @Test
    @TestotterClause("REFUND-001")
    @DisplayName("REFUND-001 full refund")
    void fullRefund() {
        // the whole amount comes back
        assertEquals(new BigDecimal("10.00"), service.refund(Money.of("10.00"), 5));
    }

    @Test
    @TestotterClause("REFUND-002")
    void lateRefund() {
        assertTrue(service.refund(amount("10.00"), 31).signum() == 0);
    }

    private static BigDecimal amount(final String text) {
        return new BigDecimal(text);
    }
}
