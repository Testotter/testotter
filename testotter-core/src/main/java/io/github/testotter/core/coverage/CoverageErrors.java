package io.github.testotter.core.coverage;

import io.github.testotter.model.TestotterException;

/** Error codes of the coverage engine (LLD §13, §17). */
public final class CoverageErrors {

  /** A test report cannot be read or parsed. */
  public static final String REPORT = "TOE-501";

  /** A coverage ratio is below its threshold. */
  public static final String BELOW_THRESHOLD = "TOE-502";

  /** A {@code coverage.json} document is malformed or has another format. */
  public static final String MALFORMED_JSON = "TOE-503";

  private CoverageErrors() {}

  static TestotterException malformedJson(final String problem, final Throwable cause) {
    return new TestotterException(
        MALFORMED_JSON,
        "malformed coverage.json: " + problem,
        "rerun testotterCoverage to write the document again",
        cause);
  }

  static TestotterException report(final String file, final String problem, final Throwable cause) {
    return new TestotterException(
        REPORT,
        "cannot read test report " + file + ": " + problem,
        "rerun the test task; delete its report directory if the problem stays",
        cause);
  }
}
