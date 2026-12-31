package com.acme.testotter.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.audit.AuditRecord;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AcmeAuditSinkTest {

  @TempDir Path dir;

  private static AuditRecord record(final String outcome, final Optional<String> reason) {
    return new AuditRecord(
        Instant.parse("2026-12-30T10:15:00Z"),
        "0.2.0",
        "generate",
        "dev",
        "payments",
        List.of("PAY-001", "PAY-002"),
        "scripted",
        "acme-approved-model",
        List.of("src/main/java/com/acme/Pay.java"),
        2,
        100,
        50,
        new BigDecimal("0.0100"),
        outcome,
        reason);
  }

  @Test
  void writesOneTabSeparatedLinePerRecord() throws IOException {
    final Path file = dir.resolve("nested/audit.tsv");
    final AcmeAuditSink sink = new AcmeAuditSink();
    sink.init(new ExtensionContext(AcmeAuditSink.EXTENSION_ID, Map.of("file", file.toString())));

    sink.record(record("accepted", Optional.empty()));
    sink.record(record("denied", Optional.of("not\tthis\r\nmodel")));

    assertThat(Files.readString(file, StandardCharsets.UTF_8))
        .isEqualTo(
            "2026-12-30T10:15:00Z\tgenerate\taccepted\tscripted\tacme-approved-model"
                + "\tPAY-001,PAY-002\t2\t100\t50\t0.0100\t\n"
                + "2026-12-30T10:15:00Z\tgenerate\tdenied\tscripted\tacme-approved-model"
                + "\tPAY-001,PAY-002\t2\t100\t50\t0.0100\tnot this  model\n");
  }

  @Test
  void aRelativeFileIsResolvedAgainstTheProjectDirectory() throws IOException {
    final AcmeAuditSink named = new AcmeAuditSink();
    final AcmeAuditSink defaulted = new AcmeAuditSink();
    named.init(
        new ExtensionContext(
            AcmeAuditSink.EXTENSION_ID, Map.of("file", "audit/acme.tsv"), Optional.of(dir)));
    defaulted.init(new ExtensionContext(AcmeAuditSink.EXTENSION_ID, Map.of(), Optional.of(dir)));

    named.record(record("accepted", Optional.empty()));
    defaulted.record(record("accepted", Optional.empty()));

    assertThat(dir.resolve("audit/acme.tsv")).isRegularFile();
    assertThat(dir.resolve("build/acme-audit/audit.tsv")).isRegularFile();
  }

  @Test
  void theDefaultFileIsUnderBuild() {
    assertThat(AcmeAuditSink.DEFAULT_FILE).isEqualTo(Path.of("build/acme-audit/audit.tsv"));
    assertThat(new AcmeAuditSink().id()).isEqualTo("acme-audit");
    assertThat(new AcmeAuditSink().spiRange()).isEqualTo("[0.1,1.0)");
  }

  @Test
  void aBlankFileSettingFailsInit() {
    final AcmeAuditSink sink = new AcmeAuditSink();

    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> sink.init(new ExtensionContext(AcmeAuditSink.EXTENSION_ID, Map.of("file", ""))))
        .withMessage("the setting 'file' must not be blank");
  }

  @Test
  void aFileThatCannotBeWrittenFails() {
    final AcmeAuditSink sink = new AcmeAuditSink(dir);

    assertThatExceptionOfType(UncheckedIOException.class)
        .isThrownBy(() -> sink.record(record("accepted", Optional.empty())))
        .withMessageStartingWith("cannot write the Acme audit file ");
  }
}
