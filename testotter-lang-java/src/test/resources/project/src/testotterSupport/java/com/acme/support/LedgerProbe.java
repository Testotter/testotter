package com.acme.support;

import io.github.testotter.junit.TestotterProbe;
import java.math.BigDecimal;

/** Reads ledger balances. */
@TestotterProbe("ledger")
public interface LedgerProbe {

    /** The balance of an account. */
    BigDecimal balance(String account);
}
