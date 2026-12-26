package io.github.testotter.core.report;

import io.github.testotter.core.coverage.CoberturaWriter;
import io.github.testotter.core.coverage.CoverageJson;
import io.github.testotter.spi.report.ReportDocument;
import io.github.testotter.spi.report.ReportKind;
import io.github.testotter.spi.report.ReportSink;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Objects;
import java.util.Set;

/**
 * Built-in sink writing {@code coverage/cobertura.xml} from the coverage report (LLD §11.4, §23.6).
 */
public final class CoberturaReportSink implements ReportSink {

  /** The file, relative to the output directory. */
  public static final String FILE = "coverage/cobertura.xml";

  private final Path projectDir;
  private final Path outputDir;
  private final Clock clock;

  /**
   * Creates the sink.
   *
   * @param projectDir the project directory, written as the Cobertura {@code <source>}
   * @param outputDir the output directory, normally {@code build/testotter}
   * @param clock the clock of the {@code timestamp} attribute
   */
  public CoberturaReportSink(final Path projectDir, final Path outputDir, final Clock clock) {
    this.projectDir = Objects.requireNonNull(projectDir, "projectDir");
    this.outputDir = Objects.requireNonNull(outputDir, "outputDir");
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  @Override
  public String id() {
    return "report-cobertura";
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
    final String xml =
        CoberturaWriter.toXml(
            CoverageJson.read(document.json()),
            ReportFiles.slashes(projectDir.toAbsolutePath().normalize()),
            clock.instant());
    ReportFiles.write(outputDir.resolve(FILE), xml);
  }
}
