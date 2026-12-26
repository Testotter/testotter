package com.acme.legacy;

import io.github.testotter.junit.TestotterExempt;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@TestotterExempt(reason = "")
class LegacyTest {

    @Test
    void inheritsTheClassExemption() {}

    @Test
    @TestotterExempt(reason = "smoke test owned by ops")
    void ownExemption() {}

    @Nested
    class Inner {

        @Test
        void inheritsFromTheOuterClass() {}
    }
}
