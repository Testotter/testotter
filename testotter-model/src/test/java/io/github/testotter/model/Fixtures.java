package io.github.testotter.model;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Deterministic test data for model tests. */
final class Fixtures {

  static final ClauseId REFUND_003 = new ClauseId("REFUND-003");

  private Fixtures() {}

  static Clause clause(
      final List<Step> steps, final List<String> notes, final Map<Integer, LineRole> roles) {
    return new Clause(
        REFUND_003,
        "Refund rejected after 30 days",
        steps,
        Optional.empty(),
        notes,
        Optional.empty(),
        Optional.of(new Pending("PAY-123", LocalDate.of(2027, 1, 31))),
        new SourceRange(25, 30),
        roles);
  }

  static Spec spec(
      final List<String> probes,
      final List<String> steering,
      final List<String> tags,
      final List<Clause> clauses) {
    return new Spec(
        Path.of("specs/payment/refund.md"),
        1,
        Level.UNIT,
        Optional.of("com.acme.payment.RefundService"),
        Optional.empty(),
        probes,
        List.of(),
        steering,
        tags,
        Optional.empty(),
        Optional.of("REFUND"),
        Optional.empty(),
        false,
        Optional.empty(),
        clauses);
  }
}
