package io.github.testotter.core.coverage;

import io.github.testotter.spi.lang.TestStatus;

/** The result of a clause's tests in this build (LLD §13). */
public enum RunResult {
  /** Every test passed. */
  PASSED,
  /** No test failed or is missing from the reports, but one was skipped. */
  SKIPPED,
  /** No test failed, but one is in no test report. */
  NOT_RUN,
  /** A test failed. */
  FAILED;

  static RunResult of(final TestStatus status) {
    return switch (status) {
      case PASSED -> PASSED;
      case SKIPPED -> SKIPPED;
      case FAILED -> FAILED;
    };
  }

  /** Returns the worse of two results, in declaration order. */
  RunResult and(final RunResult other) {
    return compareTo(other) >= 0 ? this : other;
  }
}
