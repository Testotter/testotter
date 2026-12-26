package io.github.testotter.junit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.Tag;

/**
 * Marks a test of a pending clause, expected to fail until the behaviour exists (LLD §5.5, §15).
 * Carries the JUnit tag {@code testotter-pending}, so build tools run it outside the gate.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
@Tag("testotter-pending")
public @interface TestotterPending {

  /**
   * Returns the ticket that tracks the implementation.
   *
   * @return a non-empty ticket
   */
  String ticket();

  /**
   * Returns the last day the test may stay pending.
   *
   * @return an ISO date ({@code yyyy-MM-dd}, inclusive, UTC)
   */
  String until();
}
