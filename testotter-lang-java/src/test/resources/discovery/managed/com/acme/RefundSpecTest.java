package com.acme;

import io.github.testotter.junit.TestotterClause;
import io.github.testotter.junit.TestotterPending;
import io.github.testotter.junit.TestotterSpec;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@TestotterSpec("specs/refund.md")
class RefundSpecTest {

    private int calls;

    @BeforeEach
    void setUp() {
        calls = 0;
    }

    @Test
    @TestotterClause("REFUND-001")
    void fullRefund() {}

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    @TestotterClause("REFUND-002")
    void partialRefund(int amount) {}

    @RepeatedTest(3)
    @TestotterClause("REFUND-003")
    void repeatedRefund() {}

    @TestFactory
    @TestotterClause("REFUND-004")
    Stream<DynamicTest> dynamicRefunds() {
        return Stream.empty();
    }

    @TestTemplate
    @io.github.testotter.junit.TestotterClause("REFUND-005")
    void templateRefund() {}

    @org.junit.jupiter.api.Test
    @TestotterClause(value = "REFUND-006")
    void qualifiedRefund() {}

    @Test
    @TestotterClause("REFUND-007")
    @TestotterPending(ticket = "PAY-1", until = "2027-01-31")
    void pendingRefund() {}

    void helper() {}

    @Nested
    class Window {

        @Test
        @TestotterClause("REFUND-008")
        void insideWindow() {}

        @Nested
        class Late {

            @Test
            void lateUnannotated() {}
        }
    }
}
