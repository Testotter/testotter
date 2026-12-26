package io.github.testotter.core.report;

import io.github.testotter.spi.report.ReportDocument;
import io.github.testotter.spi.report.ReportKind;
import io.github.testotter.spi.report.ReportSink;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Built-in sink writing every report as JSON under {@code build/testotter/} (LLD §23.6): {@code
 * lint/lint.json}, {@code verify/verify.json}, {@code coverage/coverage.json} and {@code
 * generate/report.json}.
 */
public final class JsonReportSink implements ReportSink {

  private final Path outputDir;

  /**
   * Creates the sink.
   *
   * @param outputDir the output directory, normally {@code build/testotter}
   */
  public JsonReportSink(final Path outputDir) {
    this.outputDir = Objects.requireNonNull(outputDir, "outputDir");
  }

  /**
   * Returns the file of a report kind, relative to the output directory.
   *
   * @param kind the kind
   * @return the relative path with {@code /} separators
   */
  public static String file(final ReportKind kind) {
    return switch (kind) {
      case LINT -> "lint/lint.json";
      case VERIFY -> "verify/verify.json";
      case COVERAGE -> "coverage/coverage.json";
      case GENERATE -> "generate/report.json";
    };
  }

  @Override
  public String id() {
    return "report-json";
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  @Override
  public Set<ReportKind> accepts() {
    return EnumSet.allOf(ReportKind.class);
  }

  @Override
  public void publish(final ReportKind kind, final ReportDocument document) {
    ReportFiles.write(outputDir.resolve(file(kind)), document.json());
  }
}
