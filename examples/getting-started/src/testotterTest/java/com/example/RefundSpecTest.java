package com.example;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.testotter.junit.TestotterClause;
import io.github.testotter.junit.TestotterSpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@TestotterSpec("specs/refund.md")
class RefundSpecTest {

    private final RefundService service = new RefundService(30);

    @Test
    @TestotterClause("REFUND-001")
    @DisplayName("REFUND-001 Full refund inside the window")
    void fullRefundInsideTheWindow() {
        assertEquals(1000, service.refund(1000, 10));
    }

    @Test
    @TestotterClause("REFUND-002")
    @DisplayName("REFUND-002 No refund after the window")
    void noRefundAfterTheWindow() {
        assertEquals(0, service.refund(1000, 31));
    }
}
