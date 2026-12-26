package io.github.testotter.core.coverage;

/** Coverage level of a clause (LLD §13). */
public enum CoverageLevel {
  /** No managed test: {@code MISSING_TEST}, or {@code PENDING} without a test. */
  L0,
  /** A managed test exists, but the clause is not {@link #L2}. */
  L1,
  /** In sync (or only inputs changed) and the test passed in this build. */
  L2,
  /** {@link #L2} and the test's strength is verified. */
  L3
}
