package io.github.testotter.core.coverage;

import static io.github.testotter.core.coverage.CoverageFixture.single;
import static io.github.testotter.core.coverage.CoverageFixture.test;
import static io.github.testotter.core.coverage.CoverageFixture.verdict;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.spi.lang.TestStatus;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** One fixture per coverage level (LLD §13). */
class CoverageEngineTest {

  private static final String ID = "REFUND-001";
  private static final Map<String, TestStatus> PASSED = Map.of(test("full"), TestStatus.PASSED);

  @Test
  void aClauseWithoutATestIsL0() {
    final ClauseCoverage coverage = single(verdict(ID, VerifyState.MISSING_TEST), PASSED, Set.of());

    assertThat(coverage.level()).isEqualTo(CoverageLevel.L0);
    assertThat(coverage.result()).isEmpty();
  }

  @Test
  void aPendingClauseWithoutATestIsL0() {
    assertThat(single(verdict(ID, VerifyState.PENDING), Map.of(), Set.of()).level())
        .isEqualTo(CoverageLevel.L0);
  }

  @Test
  void aPendingTestIsL1EvenWhenItPasses() {
    assertThat(single(verdict(ID, VerifyState.PENDING, "full"), PASSED, Set.of()).level())
        .isEqualTo(CoverageLevel.L1);
  }

  @Test
  void aPassingTestOfAChangedClauseIsL1() {
    final ClauseCoverage coverage =
        single(verdict(ID, VerifyState.SPEC_CHANGED, "full"), PASSED, Set.of(test("full")));

    assertThat(coverage.level()).isEqualTo(CoverageLevel.L1);
    assertThat(coverage.result()).contains(RunResult.PASSED);
  }

  @Test
  void aFailedSkippedOrNotRunTestIsL1() {
    final ClauseCoverage failed =
        single(
            verdict(ID, VerifyState.IN_SYNC, "full"),
            Map.of(test("full"), TestStatus.FAILED),
            Set.of());
    final ClauseCoverage skipped =
        single(
            verdict(ID, VerifyState.IN_SYNC, "full"),
            Map.of(test("full"), TestStatus.SKIPPED),
            Set.of());
    final ClauseCoverage notRun =
        single(verdict(ID, VerifyState.IN_SYNC, "full"), Map.of(), Set.of());

    assertThat(List.of(failed.level(), skipped.level(), notRun.level()))
        .containsOnly(CoverageLevel.L1);
    assertThat(List.of(failed.result(), skipped.result(), notRun.result()))
        .extracting(result -> result.orElseThrow())
        .containsExactly(RunResult.FAILED, RunResult.SKIPPED, RunResult.NOT_RUN);
  }

  @Test
  void aPassingInSyncTestIsL2() {
    assertThat(single(verdict(ID, VerifyState.IN_SYNC, "full"), PASSED, Set.of()).level())
        .isEqualTo(CoverageLevel.L2);
  }

  @Test
  void aPassingTestWithChangedInputsIsL2() {
    assertThat(single(verdict(ID, VerifyState.INPUTS_CHANGED, "full"), PASSED, Set.of()).level())
        .isEqualTo(CoverageLevel.L2);
  }

  @Test
  void aPassingStrongTestIsL3() {
    assertThat(
            single(verdict(ID, VerifyState.IN_SYNC, "full"), PASSED, Set.of(test("full"))).level())
        .isEqualTo(CoverageLevel.L3);
  }

  @Test
  void aFailingStrongTestIsL1() {
    assertThat(
            single(
                    verdict(ID, VerifyState.IN_SYNC, "full"),
                    Map.of(test("full"), TestStatus.FAILED),
                    Set.of(test("full")))
                .level())
        .isEqualTo(CoverageLevel.L1);
  }
}
