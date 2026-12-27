package io.github.testotter.engine.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileAuditSinkTest {

  @TempDir Path outputDir;

  @Test
  void appendsOneJsonLinePerRecord() throws IOException {
    final FileAuditSink sink = new FileAuditSink(outputDir);

    sink.record(AuditRecords.accepted("refund.full"));
    sink.record(AuditRecords.denied("model claude-opus-5-6 is not allowed"));

    assertThat(Files.readString(outputDir.resolve("audit/audit.jsonl"), StandardCharsets.UTF_8))
        .isEqualTo(golden("golden/audit/audit.jsonl"));
  }

  @Test
  void keepsTheRecordsOfEarlierRuns() throws IOException {
    new FileAuditSink(outputDir).record(AuditRecords.accepted("refund.full"));
    new FileAuditSink(outputDir).record(AuditRecords.accepted("refund.partial"));

    assertThat(Files.readAllLines(outputDir.resolve(FileAuditSink.FILE), StandardCharsets.UTF_8))
        .hasSize(2)
        .satisfiesExactly(
            first -> assertThat(first).contains("refund.full"),
            second -> assertThat(second).contains("refund.partial"));
  }

  @Test
  void anUnwritableFileFails() throws IOException {
    Files.writeString(outputDir.resolve("audit"), "not a directory", StandardCharsets.UTF_8);
    final FileAuditSink sink = new FileAuditSink(outputDir);

    assertThatThrownBy(() -> sink.record(AuditRecords.accepted("refund.full")))
        .isInstanceOf(UncheckedIOException.class)
        .hasMessageStartingWith("cannot write ");
  }

  private static String golden(final String name) throws IOException {
    try (InputStream in = FileAuditSinkTest.class.getResourceAsStream("/" + name)) {
      assertThat(in).as(name).isNotNull();
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
