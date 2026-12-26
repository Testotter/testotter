package com.acme;

import io.github.testotter.junit.TestotterExempt;
import io.github.testotter.junit.TestotterPending;
import org.junit.jupiter.api.Test;

class OrdersTest {

    @Test
    void plain() {}

    @Test
    @TestotterPending(ticket = " ", until = "2027-02-30")
    void invalidPending() {}

    @Test
    @TestotterPending(ticket = "PAY-2", until = "2027-03-01")
    void validPending() {}

    @Test
    @TestotterExempt("single member is not the reason")
    void singleMemberExempt() {}

    @Test
    @TestotterExempt
    void markerExempt() {}

    @Test
    @TestotterExempt(reason = Reasons.LEGACY)
    void constantReason() {}

    void notATest() {}
}
