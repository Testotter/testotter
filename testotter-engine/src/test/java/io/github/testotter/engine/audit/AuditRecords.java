package io.github.testotter.engine.audit;

import io.github.testotter.spi.audit.AuditRecord;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Audit records for the tests. */
final class AuditRecords {

  private AuditRecords() {}

  static AuditRecord accepted(final String clause) {
    return new AuditRecord(
        Instant.parse("2026-12-26T10:15:30Z"),
        "0.1.0",
        "generate",
        "ci-bot",
        "payments",
        List.of(clause),
        "anthropic",
        "claude-sonnet-5-6",
        List.of("src/main/java/com/example/Refund.java", "specs/refund.md"),
        2,
        1500,
        700,
        new BigDecimal("0.0000420"),
        "accepted",
        Optional.empty());
  }

  static AuditRecord denied(final String reason) {
    return new AuditRecord(
        Instant.parse("2026-12-26T10:16:00Z"),
        "0.1.0",
        "generate",
        "ci-bot",
        "payments",
        List.of(),
        "anthropic",
        "claude-opus-5-6",
        List.of(),
        0,
        0,
        0,
        BigDecimal.ZERO,
        "denied",
        Optional.of(reason));
  }
}
