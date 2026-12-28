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
