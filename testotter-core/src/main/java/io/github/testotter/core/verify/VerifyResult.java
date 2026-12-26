package io.github.testotter.core.verify;

import java.util.List;
import java.util.Objects;

/**
 * The verifier's states (LLD §12.4).
 *
 * @param clauses one verdict per clause: specs by path, clauses in spec order
 * @param tests verdicts of tests not reported through a clause, in discovery order
 * @param baselineCanShrink baseline entries whose test no longer exists, sorted (info)
 */
public record VerifyResult(
    List<ClauseVerdict> clauses, List<TestVerdict> tests, List<String> baselineCanShrink) {
  /** Rejects missing components and copies the lists. */
  public VerifyResult {
    clauses = List.copyOf(Objects.requireNonNull(clauses, "clauses"));
    tests = List.copyOf(Objects.requireNonNull(tests, "tests"));
    baselineCanShrink = List.copyOf(Objects.requireNonNull(baselineCanShrink, "baselineCanShrink"));
  }
}
