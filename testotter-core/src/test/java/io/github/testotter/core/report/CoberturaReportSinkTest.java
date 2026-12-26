package io.github.testotter.core.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.core.coverage.CoverageSample;
import io.github.testotter.spi.report.ReportDocument;
import io.github.testotter.spi.report.ReportKind;
import io.github.testotter.spi.report.ReportSink;
import io.github.testotter.tck.ReportSinkContract;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CoberturaReportSinkTest extends ReportSinkContract {

  private static final Instant NOW = Instant.parse("2026-12-26T10:15:30Z");

  @TempDir Path dir;

  @Override
  protected ReportSink extension() {
    return new CoberturaReportSink(
        dir, dir.resolve("build/testotter"), Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Override
  protected ReportDocument document(final ReportKind kind) {
    return new ReportDocument(CoverageSample.json());
  }

  @Test
  void theCoverageDocumentBecomesCoberturaXml() throws IOException {
    extension().publish(ReportKind.COVERAGE, new ReportDocument(CoverageSample.json()));

    final String source = dir.toAbsolutePath().normalize().toString().replace('\\', '/');
    assertThat(
            Files.readString(
                dir.resolve("build/testotter/" + CoberturaReportSink.FILE), StandardCharsets.UTF_8))
        .isEqualTo(CoverageSample.cobertura(source, NOW));
  }

  @Test
  void otherKindsAreRejected() {
    assertThatThrownBy(() -> extension().publish(ReportKind.VERIFY, new ReportDocument("{}")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("report-cobertura accepts only COVERAGE, not VERIFY");
  }
}
