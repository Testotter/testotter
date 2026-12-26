package io.github.testotter.core.verify;

/** What a state means for the build (LLD §12.3). */
public enum Outcome {
  /** Accepted. */
  PASS,
  /** Reported; does not fail the build. */
  WARN,
  /** Fails the build. */
  FAIL
}
