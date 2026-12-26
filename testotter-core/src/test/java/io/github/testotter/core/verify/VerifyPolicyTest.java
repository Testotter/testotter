package io.github.testotter.core.verify;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Default outcomes, overrides and pending expiry (LLD §12.3, T4.2). */
class VerifyPolicyTest {

  private static final LocalDate UNTIL = ReportFixture.PENDING.until();

  @ParameterizedTest
  @CsvSource({
    "IN_SYNC, PASS",
    "EXEMPT, PASS",
    "PENDING, PASS",
    "ORPHAN_BASELINE, WARN",
    "INPUTS_CHANGED, WARN",
    "MISSING_TEST, FAIL",
    "SPEC_CHANGED, FAIL",
    "TEST_EDITED, FAIL",
    "CLAUSE_REMOVED, FAIL",
    "RENAME_PENDING, FAIL",
    "DUPLICATE_TEST, FAIL",
    "ORPHAN_NEW, FAIL"
  })
  void defaultsFollowTheLld(final VerifyState state, final Outcome outcome) {
    assertThat(VerifyPolicy.defaults().outcome(state)).isEqualTo(outcome);
  }

  @Test
  void anOverrideChangesTheOutcome() {
    final VerifyResult inputsChanged =
        new VerifyResult(
            List.of(
                ReportFixture.clause("REFUND-004", VerifyState.INPUTS_CHANGED, List.of("a.B#c"))),
            List.of(),
            List.of());
    final Clock clock = ReportFixture.at(UNTIL);
    final VerifyPolicy strict =
        VerifyPolicy.defaults().with(VerifyState.INPUTS_CHANGED, Outcome.FAIL);

    assertThat(VerifyReport.judge(inputsChanged, VerifyPolicy.defaults(), clock).failed())
        .isFalse();
    assertThat(VerifyReport.judge(inputsChanged, strict, clock).failed()).isTrue();
    assertThat(VerifyPolicy.defaults().outcome(VerifyState.INPUTS_CHANGED)).isEqualTo(Outcome.WARN);
  }

  @Test
  void orphansCanBeDowngradedToWarnings() {
    final VerifyPolicy lenient = VerifyPolicy.defaults().with(VerifyState.ORPHAN_NEW, Outcome.WARN);

    assertThat(
            VerifyReport.judge(ReportFixture.hldExample(), lenient, ReportFixture.at(UNTIL))
                .counts(Outcome.FAIL))
        .containsOnlyKeys(VerifyState.TEST_EDITED);
  }

  @Test
  void pendingPassesThroughItsUntilDateAndFailsTheNextUtcDay() {
    final VerifyResult result =
        new VerifyResult(List.of(ReportFixture.pending("REFUND-008")), List.of(), List.of());

    final VerifyReport lastDay =
        VerifyReport.judge(result, VerifyPolicy.defaults(), ReportFixture.endOf(UNTIL));
    final VerifyReport nextDay =
        VerifyReport.judge(result, VerifyPolicy.defaults(), ReportFixture.at(UNTIL.plusDays(1)));

    assertThat(lastDay.failed()).isFalse();
    assertThat(lastDay.clauses().get(0).expired()).isFalse();
    assertThat(nextDay.failed()).isTrue();
    assertThat(nextDay.clauses().get(0).expired()).isTrue();
    assertThat(nextDay.evaluationDate()).isEqualTo(UNTIL.plusDays(1));
  }

  @Test
  void theEvaluationDateIsUtcWhateverTheClockZone() {
    final Clock lateUtcDay =
        Clock.fixed(ReportFixture.endOf(UNTIL).instant(), ZoneId.of("Pacific/Kiritimati"));

    assertThat(
            VerifyReport.judge(
                    new VerifyResult(
                        List.of(ReportFixture.pending("REFUND-008")), List.of(), List.of()),
                    VerifyPolicy.defaults(),
                    lateUtcDay)
                .failed())
        .isFalse();
  }

  @Test
  void aPendingVerdictWithoutAMarkerUsesThePolicy() {
    final VerifyResult result =
        new VerifyResult(
            List.of(ReportFixture.clause("REFUND-008", VerifyState.PENDING, List.of())),
            List.of(),
            List.of());

    assertThat(
            VerifyReport.judge(
                    result, VerifyPolicy.defaults(), ReportFixture.at(UNTIL.plusYears(9)))
                .failed())
        .isFalse();
  }

  @Test
  void failingTestVerdictsFailTheReport() {
    final VerifyResult orphan =
        new VerifyResult(
            List.of(),
            List.of(
                ReportFixture.test("a.B#exempt", VerifyState.EXEMPT, false, Optional.empty()),
                ReportFixture.test("a.B#new", VerifyState.ORPHAN_NEW, false, Optional.empty())),
            List.of());
    final VerifyResult exempt =
        new VerifyResult(
            List.of(),
            List.of(ReportFixture.test("a.B#exempt", VerifyState.EXEMPT, false, Optional.empty())),
            List.of());

    assertThat(
            VerifyReport.judge(orphan, VerifyPolicy.defaults(), ReportFixture.at(UNTIL)).failed())
        .isTrue();
    assertThat(
            VerifyReport.judge(exempt, VerifyPolicy.defaults(), ReportFixture.at(UNTIL)).failed())
        .isFalse();
  }

  @Test
  void everyStateNeedsAnOutcome() {
    final Map<VerifyState, Outcome> partial = new EnumMap<>(VerifyState.class);
    partial.put(VerifyState.IN_SYNC, Outcome.PASS);

    assertThatThrownBy(() -> new VerifyPolicy(partial))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageStartingWith("no outcome for ");
  }

  @Test
  void countsGroupVerdictsByStateInStateOrder() {
    final VerifyReport report =
        VerifyReport.judge(
            ReportFixture.everyState(), VerifyPolicy.defaults(), ReportFixture.at(UNTIL));

    assertThat(report.counts(Outcome.FAIL))
        .containsExactly(
            Map.entry(VerifyState.MISSING_TEST, 1),
            Map.entry(VerifyState.SPEC_CHANGED, 1),
            Map.entry(VerifyState.TEST_EDITED, 4),
            Map.entry(VerifyState.CLAUSE_REMOVED, 1),
            Map.entry(VerifyState.RENAME_PENDING, 1),
            Map.entry(VerifyState.DUPLICATE_TEST, 1),
            Map.entry(VerifyState.ORPHAN_NEW, 1));
    assertThat(report.counts(Outcome.WARN))
        .containsExactly(
            Map.entry(VerifyState.INPUTS_CHANGED, 1), Map.entry(VerifyState.ORPHAN_BASELINE, 1));
  }
}
