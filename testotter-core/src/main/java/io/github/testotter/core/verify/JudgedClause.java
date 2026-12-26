package io.github.testotter.core.verify;

import java.util.Objects;

/**
 * A clause verdict with its outcome under a policy (LLD §12.3).
 *
 * @param verdict the verdict
 * @param outcome the outcome
 * @param expired whether the verdict is {@code PENDING} and its {@code until} date has passed
 */
public record JudgedClause(ClauseVerdict verdict, Outcome outcome, boolean expired) {
  /** Rejects missing components. */
  public JudgedClause {
    Objects.requireNonNull(verdict, "verdict");
    Objects.requireNonNull(outcome, "outcome");
  }
}
