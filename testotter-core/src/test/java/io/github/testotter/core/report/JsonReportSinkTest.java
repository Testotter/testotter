package io.github.testotter.core.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.spi.report.ReportDocument;
import io.github.testotter.spi.report.ReportKind;
import io.github.testotter.spi.report.ReportSink;
import io.github.testotter.tck.ReportSinkContract;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JsonReportSinkTest extends ReportSinkContract {

  @TempDir Path dir;

  @Override
  protected ReportSink extension() {
    return new JsonReportSink(dir);
  }

  @Test
  void everyKindIsWrittenToItsFile() throws IOException {
    for (final ReportKind kind : ReportKind.values()) {
      extension().publish(kind, new ReportDocument("{\"kind\": \"" + kind + "\"}\n"));
    }

    assertThat(Files.readString(dir.resolve("lint/lint.json"), StandardCharsets.UTF_8))
        .isEqualTo("{\"kind\": \"LINT\"}\n");
    assertThat(dir.resolve("verify/verify.json")).exists();
    assertThat(dir.resolve("coverage/coverage.json")).exists();
    assertThat(dir.resolve("generate/report.json")).exists();
  }

  @Test
  void aWriteFailureIsUnchecked() throws IOException {
    Files.writeString(dir.resolve("lint"), "a file, not a directory");

    assertThatThrownBy(() -> extension().publish(ReportKind.LINT, new ReportDocument("{}")))
        .isInstanceOf(UncheckedIOException.class)
        .hasMessageContaining("cannot write");
  }
}
