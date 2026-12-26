package io.github.testotter.core.report;

import io.github.testotter.core.coverage.ClauseCoverage;
import io.github.testotter.core.coverage.CoverageJson;
import io.github.testotter.core.coverage.CoverageReport;
import io.github.testotter.core.coverage.HtmlReportWriter;
import io.github.testotter.spi.report.ReportDocument;
import io.github.testotter.spi.report.ReportKind;
import io.github.testotter.spi.report.ReportSink;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Built-in sink writing the HTML report to {@code coverage/html/} (LLD §11.5, §23.6). Spec sources
 * are read from the project directory.
 */
public final class HtmlReportSink implements ReportSink {

  /** The report directory, relative to the output directory. */
  public static final String DIRECTORY = "coverage/html";

  private final Path projectDir;
  private final Path outputDir;

  /**
   * Creates the sink.
   *
   * @param projectDir the project directory the spec paths are relative to
   * @param outputDir the output directory, normally {@code build/testotter}
   */
  public HtmlReportSink(final Path projectDir, final Path outputDir) {
    this.projectDir = Objects.requireNonNull(projectDir, "projectDir");
    this.outputDir = Objects.requireNonNull(outputDir, "outputDir");
  }

  @Override
  public String id() {
    return "report-html";
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  @Override
  public Set<ReportKind> accepts() {
    return Set.of(ReportKind.COVERAGE);
  }

  @Override
  public void publish(final ReportKind kind, final ReportDocument document) {
    ReportFiles.requireCoverage(id(), kind);
    final CoverageReport report = CoverageJson.read(document.json());
    final Map<String, String> sources = new HashMap<>();
    for (final ClauseCoverage clause : report.clauses()) {
      sources.computeIfAbsent(clause.spec(), spec -> ReportFiles.read(projectDir.resolve(spec)));
    }
    final Path directory = outputDir.resolve(DIRECTORY);
    final Path root =
        directory.toAbsolutePath().normalize().relativize(projectDir.toAbsolutePath().normalize());
    final Map<String, String> pages =
        HtmlReportWriter.render(report, sources, ReportFiles.slashes(root) + "/");
    pages.forEach((page, html) -> ReportFiles.write(directory.resolve(page), html));
  }
}
