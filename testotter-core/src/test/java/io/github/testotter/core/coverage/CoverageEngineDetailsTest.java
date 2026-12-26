package io.github.testotter.core.coverage;

import static io.github.testotter.core.coverage.CoverageFixture.single;
import static io.github.testotter.core.coverage.CoverageFixture.test;
import static io.github.testotter.core.coverage.CoverageFixture.verdict;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.core.verify.VerifyResult;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.LineRole;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.TestStatus;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Results of several tests, clause lines and inconsistent input (LLD §11.3, §13). */
class CoverageEngineDetailsTest {

  private static final String ID = "REFUND-001";
  private static final Map<String, TestStatus> PASSED = Map.of(test("full"), TestStatus.PASSED);

  @Test
  void theWorstResultOfSeveralTestsCounts() {
    final ClauseCoverage notRun =
        single(verdict(ID, VerifyState.DUPLICATE_TEST, "full", "other"), PASSED, Set.of());
    final ClauseCoverage failed =
        single(
            verdict(ID, VerifyState.DUPLICATE_TEST, "full", "other"),
            Map.of(test("other"), TestStatus.FAILED),
            Set.of());
    final ClauseCoverage failedFirst =
        single(
            verdict(ID, VerifyState.DUPLICATE_TEST, "other", "full"),
            Map.of(test("other"), TestStatus.FAILED, test("full"), TestStatus.PASSED),
            Set.of());

    assertThat(notRun.result()).contains(RunResult.NOT_RUN);
    assertThat(failedFirst.result()).contains(RunResult.FAILED);
    assertThat(failed.result()).contains(RunResult.FAILED);
    assertThat(failed.level()).isEqualTo(CoverageLevel.L1);
  }

  @Test
  void proseLinesAreLeftOut() {
    final ClauseCoverage coverage =
        single(verdict(ID, VerifyState.IN_SYNC, "full"), PASSED, Set.of());

    assertThat(coverage.lines())
        .containsExactly(
            Map.entry(8, LineRole.HEADING),
            Map.entry(10, LineRole.GIVEN),
            Map.entry(11, LineRole.WHEN),
            Map.entry(12, LineRole.THEN));
  }

  @Test
  void aVerdictWithoutItsClauseIsRejected() {
    final VerifyResult verify =
        new VerifyResult(
            List.of(verdict("REFUND-009", VerifyState.MISSING_TEST)), List.of(), List.of());
    final List<Spec> specs = List.of(CoverageFixture.spec(CoverageFixture.SPEC, List.of(ID)));
    final CoverageInput input =
        new CoverageInput(
            specs, verify, new TestResults(Map.of(), List.of()), Set.of(), Map.of(), Map.of());

    assertThatThrownBy(() -> CoverageEngine.compute(input))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("no clause REFUND-009 in spec specs/payment/refund.md");
  }
}
