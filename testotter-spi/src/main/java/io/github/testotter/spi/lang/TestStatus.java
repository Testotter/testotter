package io.github.testotter.spi.lang;

/** Status of a test run (LLD §9.5). */
public enum TestStatus {
  /** The test passed. */
  PASSED,
  /** The test failed or errored. */
  FAILED,
  /** The test was skipped or aborted. */
  SKIPPED
}
