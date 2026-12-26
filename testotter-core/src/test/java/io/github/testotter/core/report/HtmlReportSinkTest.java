package io.github.testotter.core.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.core.coverage.CoverageSample;
import io.github.testotter.spi.report.ReportDocument;
import io.github.testotter.spi.report.ReportKind;
import io.github.testotter.spi.report.ReportSink;
import io.github.testotter.tck.ReportSinkContract;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HtmlReportSinkTest extends ReportSinkContract {

  @TempDir Path dir;

  @BeforeEach
  void copySpecs() throws IOException {
    CoverageSample.copySpecs(dir);
  }

  @Override
  protected ReportSink extension() {
    return new HtmlReportSink(dir, dir.resolve("build/testotter"));
  }

  @Override
  protected ReportDocument document(final ReportKind kind) {
    return new ReportDocument(CoverageSample.json());
  }

  @Test
  void everyPageIsWrittenWithLinksToTheProject() throws IOException {
    extension().publish(ReportKind.COVERAGE, new ReportDocument(CoverageSample.json()));

    final Path html = dir.resolve("build/testotter/" + HtmlReportSink.DIRECTORY);
    final Map<String, String> expected = CoverageSample.html("../../../../");
    final Map<String, String> written =
        expected.keySet().stream()
            .collect(Collectors.toMap(page -> page, page -> read(html.resolve(page))));

    assertThat(written).isNotEmpty().isEqualTo(expected);
  }

  private static String read(final Path file) {
    try {
      return Files.readString(file, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  @Test
  void aMissingSpecSourceIsUnchecked() throws IOException {
    Files.delete(dir.resolve("specs/payment/refund.md"));
    final ReportSink sink = extension();
    final ReportDocument document = new ReportDocument(CoverageSample.json());

    assertThatThrownBy(() -> sink.publish(ReportKind.COVERAGE, document))
        .isInstanceOf(UncheckedIOException.class)
        .hasMessageContaining("cannot read");
  }

  @Test
  void otherKindsAreRejected() {
    assertThatThrownBy(() -> extension().publish(ReportKind.LINT, new ReportDocument("{}")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("report-html accepts only COVERAGE, not LINT");
  }
}
