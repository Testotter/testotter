package io.github.testotter.spi.report;

/** Kind of report (LLD §23.6). */
public enum ReportKind {
  /** {@code lint.json}. */
  LINT,
  /** {@code verify.json}. */
  VERIFY,
  /** {@code coverage.json}. */
  COVERAGE,
  /** Generation {@code report.json}. */
  GENERATE
}
