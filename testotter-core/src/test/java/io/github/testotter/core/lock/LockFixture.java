package io.github.testotter.core.lock;

import io.github.testotter.model.ClauseId;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The lock file of {@code golden/lock/refund.md.lock.json}. */
final class LockFixture {

  static final String SPEC = "specs/payment/refund.md";

  private LockFixture() {}

  static LockFile lock() {
    final LockEntry first =
        new LockEntry(
            "sha256:c3",
            "sha256:i3",
            "com.acme.payment.RefundServiceSpecTest#refundRejectedAfter30Days",
            "sha256:t3",
            List.of(2, 3),
            List.of(new ClauseId("REFUND-002")),
            new Provenance(
                "anthropic",
                "model-x",
                "junit-unit@1",
                "sha256:st",
                "sha256:su",
                "sha256:sp",
                false,
                Instant.parse("2026-12-19T10:40:00Z"),
                "0.2.0"),
            Optional.empty());
    final LockEntry second =
        new LockEntry(
            "sha256:c10",
            "sha256:i10",
            "com.acme.payment.RefundServiceSpecTest#refundAmountValidation",
            "sha256:t10",
            List.of(),
            List.of(),
            new Provenance(
                "manual",
                "",
                "",
                "sha256:st",
                "sha256:su",
                "sha256:sp",
                true,
                Instant.parse("2026-12-20T08:00:00Z"),
                "0.2.0"),
            Optional.of(
                new Review(
                    Review.Verdict.CONSISTENT,
                    "sha256:c10",
                    "sha256:t10",
                    "asserts both outcomes")));
    return LockFile.of(
        SPEC,
        "com.acme.payment.RefundServiceSpecTest",
        "sha256:fx",
        Map.of(new ClauseId("REFUND-010"), second, new ClauseId("REFUND-003"), first));
  }

  static String golden() throws IOException {
    try (InputStream in =
        LockFixture.class.getResourceAsStream("/golden/lock/refund.md.lock.json")) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
