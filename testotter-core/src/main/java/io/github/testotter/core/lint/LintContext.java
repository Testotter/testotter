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
 * @param testMethods test method name lookup (TOL016)
 */
public record LintContext(
    SymbolLookup symbols,
    LockLookup locks,
    SteeringLookup steering,
    TestClassLookup testClasses,
    TestMethodLookup testMethods) {

  /** Rejects missing lookups. */
  public LintContext {
    Objects.requireNonNull(symbols, "symbols");
    Objects.requireNonNull(locks, "locks");
    Objects.requireNonNull(steering, "steering");
    Objects.requireNonNull(testClasses, "testClasses");
    Objects.requireNonNull(testMethods, "testMethods");
  }

  /**
   * A context without test method names ({@link TestMethodLookup#NONE}).
   *
   * @param symbols subject, driver, probe and fixtures lookup
   * @param locks lock file lookup
   * @param steering steering rule-set lookup
   * @param testClasses test class name lookup
   */
  public LintContext(
      final SymbolLookup symbols,
      final LockLookup locks,
      final SteeringLookup steering,
      final TestClassLookup testClasses) {
    this(symbols, locks, steering, testClasses, TestMethodLookup.NONE);
  }
}
