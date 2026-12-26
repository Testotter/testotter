package io.github.testotter.core.coverage;

import io.github.testotter.model.TestotterException;

/** Error codes of the coverage engine (LLD §13, §17). */
public final class CoverageErrors {

  /** A test report cannot be read or parsed. */
  public static final String REPORT = "TOE-501";

  /** A coverage ratio is below its threshold. */
  public static final String BELOW_THRESHOLD = "TOE-502";

  private CoverageErrors() {}

  static TestotterException report(final String file, final String problem, final Throwable cause) {
    return new TestotterException(
        REPORT,
        "cannot read test report " + file + ": " + problem,
        "rerun the test task; delete its report directory if the problem stays",
        cause);
  }
}
