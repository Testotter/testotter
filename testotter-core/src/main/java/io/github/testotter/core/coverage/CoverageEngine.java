package io.github.testotter.core.coverage;

import io.github.testotter.core.verify.ClauseVerdict;
import io.github.testotter.core.verify.VerifyResult;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.Clause;
import io.github.testotter.model.LineRole;
import io.github.testotter.model.Spec;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Computes the coverage level of every clause (LLD §13). */
public final class CoverageEngine {

  private CoverageEngine() {}

  /**
   * Computes the coverage of every clause verdict.
   *
   * @param specs the parsed specs, for the line roles of each clause
   * @param verify the verifier result of the same specs
   * @param results the test results of this build
   * @param strongTests the tests whose strength is verified: in Phase 1 the integration tests that
   *     pass guardrails G006 and G009 on the current source; unit tests are never strong
   * @return one entry per clause verdict, in verdict order
   * @throws IllegalArgumentException if a verdict names a clause that is not in {@code specs}
   */
  public static CoverageReport compute(
      final List<Spec> specs,
      final VerifyResult verify,
      final TestResults results,
      final Set<String> strongTests) {
    final Map<String, Clause> clauses = new HashMap<>();
    for (final Spec spec : specs) {
      final String path = spec.path().toString().replace('\\', '/');
      spec.clauses().forEach(clause -> clauses.put(key(path, clause.id().value()), clause));
    }
    final List<ClauseCoverage> coverage = new ArrayList<>();
    for (final ClauseVerdict verdict : verify.clauses()) {
      final Clause clause = clauses.get(key(verdict.spec(), verdict.clause().value()));
      if (clause == null) {
        throw new IllegalArgumentException(
            "no clause " + verdict.clause().value() + " in spec " + verdict.spec());
      }
      final Optional<RunResult> result = result(verdict.tests(), results);
      coverage.add(
          new ClauseCoverage(
              verdict.spec(),
              verdict.clause(),
              verdict.state(),
              verdict.tests(),
              result,
              level(verdict, result, strongTests),
              lines(clause)));
    }
    return new CoverageReport(coverage);
  }

  private static String key(final String spec, final String clause) {
    return spec + "#" + clause;
  }

  private static Optional<RunResult> result(final List<String> tests, final TestResults results) {
    return tests.stream()
        .map(test -> results.status(test).map(RunResult::of).orElse(RunResult.NOT_RUN))
        .reduce(RunResult::and);
  }

  private static CoverageLevel level(
      final ClauseVerdict verdict, final Optional<RunResult> result, final Set<String> strong) {
    if (verdict.tests().isEmpty()) {
      return CoverageLevel.L0;
    }
    final boolean synced =
        verdict.state() == VerifyState.IN_SYNC || verdict.state() == VerifyState.INPUTS_CHANGED;
    if (!synced || result.orElseThrow() != RunResult.PASSED) {
      return CoverageLevel.L1;
    }
    return strong.containsAll(verdict.tests()) ? CoverageLevel.L3 : CoverageLevel.L2;
  }

  private static Map<Integer, LineRole> lines(final Clause clause) {
    final Map<Integer, LineRole> lines = new HashMap<>(clause.lineRoles());
    lines.values().removeIf(role -> role == LineRole.PROSE);
    return lines;
  }
}
