package io.github.testotter.core.verify;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Pending;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

/** Verify results with every reported state, for the policy and report tests. */
final class ReportFixture {

  static final Pending PENDING = new Pending("PAY-1", LocalDate.of(2027, 1, 31));
  static final String SPEC = "specs/payment/refund.md";
  static final String CLASS = "com.acme.payment.RefundServiceSpecTest";

  private ReportFixture() {}

  static ClauseVerdict clause(final String id, final VerifyState state, final List<String> tests) {
    return new ClauseVerdict(SPEC, new ClauseId(id), state, tests, Optional.empty());
  }

  static ClauseVerdict pending(final String id) {
    return new ClauseVerdict(
        SPEC, new ClauseId(id), VerifyState.PENDING, List.of(), Optional.of(PENDING));
  }

  static TestVerdict test(
      final String id,
      final VerifyState state,
      final boolean managed,
      final Optional<String> clause) {
    return new TestVerdict(
        id,
        state,
        managed,
        managed ? Optional.of(SPEC) : Optional.empty(),
        clause.map(ClauseId::new));
  }

  /** The HLD example: one edited test and one new orphan. */
  static VerifyResult hldExample() {
    return new VerifyResult(
        List.of(
            clause("REFUND-001", VerifyState.IN_SYNC, List.of(CLASS + "#fullRefund")),
            clause(
                "REFUND-003",
                VerifyState.TEST_EDITED,
                List.of(CLASS + "#refundRejectedAfter30Days"))),
        List.of(
            test(
                "com.acme.payment.PaymentServiceTest#refundTwiceIsRejected",
                VerifyState.ORPHAN_NEW,
                false,
                Optional.empty())),
        List.of());
  }

  /** One verdict per reported state, plus a shrinking baseline. */
  static VerifyResult everyState() {
    return new VerifyResult(
        List.of(
            clause("REFUND-001", VerifyState.IN_SYNC, List.of(CLASS + "#inSync")),
            clause("REFUND-002", VerifyState.MISSING_TEST, List.of()),
            clause("REFUND-003", VerifyState.SPEC_CHANGED, List.of(CLASS + "#changed")),
            clause("REFUND-004", VerifyState.INPUTS_CHANGED, List.of(CLASS + "#inputs")),
            clause("REFUND-005", VerifyState.TEST_EDITED, List.of(CLASS + "#edited")),
            clause("REFUND-006", VerifyState.RENAME_PENDING, List.of()),
            clause(
                "REFUND-007",
                VerifyState.DUPLICATE_TEST,
                List.of(CLASS + "#one", CLASS + "$Nested#two")),
            pending("REFUND-008")),
        List.of(
            test(CLASS + "#stale", VerifyState.CLAUSE_REMOVED, true, Optional.of("REFUND-099")),
            test(CLASS + "#extra", VerifyState.TEST_EDITED, true, Optional.empty()),
            test(
                "com.acme.payment.CopySpecTest#a",
                VerifyState.TEST_EDITED,
                true,
                Optional.of("REFUND-001")),
            new TestVerdict(
                "com.acme.LooseTest#a",
                VerifyState.TEST_EDITED,
                true,
                Optional.empty(),
                Optional.of(new ClauseId("REFUND-001"))),
            test("LegacyTest#old", VerifyState.ORPHAN_BASELINE, false, Optional.empty()),
            test("com.acme.NewTest#added", VerifyState.ORPHAN_NEW, false, Optional.empty()),
            test("com.acme.arch.RulesTest#layers", VerifyState.EXEMPT, false, Optional.empty())),
        List.of("com.acme.GoneTest#gone"));
  }

  /** A clock at the start of a UTC day. */
  static Clock at(final LocalDate day) {
    return Clock.fixed(day.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
  }

  /** A clock one nanosecond before the end of a UTC day. */
  static Clock endOf(final LocalDate day) {
    final Instant end = day.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).minusNanos(1);
    return Clock.fixed(end, ZoneOffset.UTC);
  }
}
