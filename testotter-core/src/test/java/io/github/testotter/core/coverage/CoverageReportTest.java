package io.github.testotter.core.coverage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.LineRole;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Counts, ratios and thresholds (LLD §11.3, §13). */
class CoverageReportTest {

  /** The §11.3 example: 42 clauses, 2 at L0, 3 at L1, 30 at L2 and 7 at L3. */
  static CoverageReport lldExample() {
    final List<ClauseCoverage> clauses = new ArrayList<>();
    add(clauses, CoverageLevel.L0, 2);
    add(clauses, CoverageLevel.L1, 3);
    add(clauses, CoverageLevel.L2, 30);
    add(clauses, CoverageLevel.L3, 7);
    return new CoverageReport(clauses);
  }

  private static void add(
      final List<ClauseCoverage> clauses, final CoverageLevel level, final int count) {
    for (int i = 0; i < count; i++) {
      clauses.add(
          new ClauseCoverage(
              CoverageFixture.SPEC,
              new ClauseId("REFUND-%03d".formatted(clauses.size() + 1)),
              VerifyState.IN_SYNC,
              List.of(),
              Optional.empty(),
              level,
              Map.of(),
              Set.of()));
    }
  }

  @Test
  void ratiosFollowTheLevels() {
    final CoverageReport report = lldExample();

    assertThat(report.count(CoverageLevel.L2)).isEqualTo(30);
    assertThat(report.passingRatio()).isCloseTo(37.0 / 42, within(1e-12));
    assertThat(report.strongRatio()).isCloseTo(7.0 / 42, within(1e-12));
  }

  @Test
  void onlyL2AndL3Pass() {
    assertThat(CoverageLevel.values())
        .filteredOn(CoverageLevel::passing)
        .containsExactly(CoverageLevel.L2, CoverageLevel.L3);
  }

  @Test
  void aReportWithoutClausesIsFullyCovered() {
    final CoverageReport report = new CoverageReport(List.of());

    assertThat(report.passingRatio()).isEqualTo(1.0);
    assertThat(report.strongRatio()).isEqualTo(1.0);
  }

  @Test
  void thresholdsListEveryBreach() {
    final CoverageReport report = lldExample();

    assertThat(new CoverageThresholds(0.9, 0.2).breaches(report))
        .containsExactly(
            new ThresholdBreach(CoverageThresholds.MIN_PASSING, 37.0 / 42, 0.9),
            new ThresholdBreach(CoverageThresholds.MIN_STRONG, 7.0 / 42, 0.2));
    assertThat(new CoverageThresholds(37.0 / 42, 7.0 / 42).breaches(report)).isEmpty();
    assertThat(CoverageThresholds.defaults().breaches(report)).isEmpty();
  }

  @Test
  void aBreachIsATypedFailure() {
    final CoverageThresholds thresholds = new CoverageThresholds(0.5, 0.2);

    assertThatThrownBy(() -> thresholds.enforce(lldExample()))
        .isInstanceOfSatisfying(
            io.github.testotter.model.TestotterException.class,
            e -> assertThat(e.code()).isEqualTo(CoverageErrors.BELOW_THRESHOLD))
        .hasMessage("coverage below threshold: coverage.minStrong 0.17 < 0.20");
    assertThatThrownBy(() -> new CoverageThresholds(0.9, 0.2).enforce(lldExample()))
        .hasMessage(
            "coverage below threshold: coverage.minPassing 0.88 < 0.90,"
                + " coverage.minStrong 0.17 < 0.20");
  }

  @Test
  void aReportAtTheThresholdPasses() {
    final CoverageThresholds thresholds = new CoverageThresholds(37.0 / 42, 7.0 / 42);

    thresholds.enforce(lldExample());

    assertThat(thresholds.breaches(lldExample())).isEmpty();
  }

  @Test
  void thresholdsMustBeRatios() {
    assertThatThrownBy(() -> new CoverageThresholds(-0.1, 0))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("coverage.minPassing must be between 0 and 1: -0.1");
    assertThatThrownBy(() -> new CoverageThresholds(0, 1.5))
        .hasMessage("coverage.minStrong must be between 0 and 1: 1.5");
    assertThatThrownBy(() -> new CoverageThresholds(Double.NaN, 0))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void clauseCoverageCopiesAndSortsItsCollections() {
    final List<CoveredTest> tests =
        new ArrayList<>(List.of(new CoveredTest("A#m", Optional.empty())));
    final Set<Integer> asserted = new HashSet<>(Set.of(9));
    final Map<Integer, LineRole> lines =
        new HashMap<>(Map.of(9, LineRole.THEN, 3, LineRole.HEADING));

    final ClauseCoverage coverage =
        new ClauseCoverage(
            CoverageFixture.SPEC,
            new ClauseId("REFUND-001"),
            VerifyState.IN_SYNC,
            tests,
            Optional.of(RunResult.PASSED),
            CoverageLevel.L2,
            lines,
            asserted);
    tests.clear();
    lines.clear();
    asserted.clear();

    assertThat(coverage.tests()).extracting(CoveredTest::id).containsExactly("A#m");
    assertThat(coverage.assertedThenLines()).containsExactly(9);
    assertThat(coverage.lines().keySet()).containsExactly(3, 9);
  }
}
