package com.acme;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class LegacyRefundTest {

    @Test
    void zeroAmountRefundsNothing() {
        assertThat(new RefundService(30).refund(BigDecimal.ZERO, 1)).isZero();
    }
}
