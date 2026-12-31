package io.github.testotter.core.lint;

import io.github.testotter.spi.lang.SymbolLookup;
import java.util.Objects;

/**
 * The lookups lint rules read data through (LLD §6).
 *
 * @param symbols subject, driver, probe and fixtures lookup
 * @param locks lock file lookup
 * @param steering steering rule-set lookup
 * @param testClasses test class name lookup
 */
public record LintContext(
    SymbolLookup symbols, LockLookup locks, SteeringLookup steering, TestClassLookup testClasses) {

  /** Rejects missing lookups. */
  public LintContext {
    Objects.requireNonNull(symbols, "symbols");
    Objects.requireNonNull(locks, "locks");
    Objects.requireNonNull(steering, "steering");
    Objects.requireNonNull(testClasses, "testClasses");
  }
}
