package io.github.testotter.core.verify;

import java.util.Objects;

/**
 * A test verdict with its outcome under a policy (LLD §12.3).
 *
 * @param verdict the verdict
 * @param outcome the outcome
 */
public record JudgedTest(TestVerdict verdict, Outcome outcome) {
  /** Rejects missing components. */
  public JudgedTest {
    Objects.requireNonNull(verdict, "verdict");
    Objects.requireNonNull(outcome, "outcome");
  }
}
