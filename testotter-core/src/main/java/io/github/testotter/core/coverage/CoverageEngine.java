package io.github.testotter.core.coverage;

import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.verify.ClauseVerdict;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.Clause;
import io.github.testotter.model.LineRole;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/** Computes the coverage level of every clause (LLD §13). */
public final class CoverageEngine {

  private CoverageEngine() {}

  /**
   * Computes the coverage of every clause verdict.
   *
   * @param input the specs, verifier result, test results, strong tests, locks and test files
   * @return one entry per clause verdict, in verdict order
   * @throws IllegalArgumentException if a verdict names a clause that is not in the specs
   */
  public static CoverageReport compute(final CoverageInput input) {
    final SpecClauses clauses = new SpecClauses(input.specs());
    final List<ClauseCoverage> coverage = new ArrayList<>();
    for (final ClauseVerdict verdict : input.verify().clauses()) {
      final Clause clause = clauses.get(verdict.spec(), verdict.clause());
      final Optional<RunResult> result = result(verdict.tests(), input.results());
      coverage.add(
          new ClauseCoverage(
              verdict.spec(),
              verdict.clause(),
              verdict.state(),
              verdict.tests().stream()
                  .map(test ->
                      new CoveredTest(test, Optional.ofNullable(input.testFiles().get(test))))
                  .toList(),
              result,
              level(verdict, result, input.strongTests()),
              lines(clause),
              asserted(clause, entry(input.locks(), verdict))));
    }
    return new CoverageReport(coverage);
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

  private static Optional<LockEntry> entry(
      final Map<String, LockFile> locks, final ClauseVerdict verdict) {
    return Optional.ofNullable(locks.get(verdict.spec()))
        .map(lock -> lock.clauses().get(verdict.clause()));
  }

  /** Maps the asserted step indexes to the current lines of their {@code Then} steps (§11.4). */
  private static Set<Integer> asserted(final Clause clause, final Optional<LockEntry> entry) {
    final Set<Integer> lines = new TreeSet<>();
    for (final int index : entry.map(LockEntry::assertedThenSteps).orElse(List.of())) {
      if (index >= 0 && index < clause.steps().size()) {
        final int line = clause.steps().get(index).line();
        if (clause.lineRoles().get(line) == LineRole.THEN) {
          lines.add(line);
        }
      }
    }
    return lines;
  }
}
