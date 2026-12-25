package io.github.testotter.core.lint;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LintReportTest {

  private static final List<LintFinding> FINDINGS =
      List.of(
          new LintFinding(
              "TOL001",
              Severity.ERROR,
              "specs/refund.md",
              12,
              "level-2 heading without clause ID: 'Refund \"partial\"'",
              Optional.of(new Fix(12, Optional.of("## REFUND-004 Refund")))),
          new LintFinding(
              "TOL010",
              Severity.WARN,
              "specs/refund.md",
              4,
              "unknown front matter key 'owner'",
              Optional.empty()));

  private static String golden() throws IOException {
    try (InputStream in = LintReportTest.class.getResourceAsStream("/golden/lint/lint.json")) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  @Test
  void rendersTheGoldenReport() throws IOException {
    assertThat(LintReport.toJson(FINDINGS)).isEqualTo(golden());
  }

  @Test
  void emptyReportHasNoFindings() {
    assertThat(LintReport.toJson(List.of()))
        .contains("\"errors\" : 0", "\"warnings\" : 0", "\"findings\" : [ ]");
  }

  @Test
  void writesTheReportCreatingDirectories(@TempDir final Path dir) throws IOException {
    final Path file = dir.resolve("build/testotter/lint/lint.json");

    LintReport.write(file, FINDINGS);

    assertThat(Files.readString(file)).isEqualTo(golden());
  }
}
