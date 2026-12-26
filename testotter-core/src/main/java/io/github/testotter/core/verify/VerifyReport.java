package io.github.testotter.core.verify;

import io.github.testotter.model.Pending;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * A verify result judged by a policy on an evaluation date (LLD §12.3, §12.4).
 *
 * @param clauses the clause verdicts with their outcomes, in result order
 * @param tests the test verdicts with their outcomes, in result order
 * @param baselineCanShrink baseline entries whose test no longer exists (info)
 * @param evaluationDate the UTC date pending markers were evaluated on
 */
public record VerifyReport(
    List<JudgedClause> clauses,
    List<JudgedTest> tests,
    List<String> baselineCanShrink,
    LocalDate evaluationDate) {

  /** Rejects missing components and copies the lists. */
  public VerifyReport {
    clauses = List.copyOf(clauses);
    tests = List.copyOf(tests);
    baselineCanShrink = List.copyOf(baselineCanShrink);
    Objects.requireNonNull(evaluationDate, "evaluationDate");
  }

  /**
   * Judges a result. A {@code PENDING} clause has the policy's outcome through its {@code until}
   * date (inclusive, UTC) and fails from the next UTC day.
   *
   * @param result the verify result
   * @param policy the policy
   * @param clock the clock; its instant gives the UTC evaluation date
   * @return the report
   */
  public static VerifyReport judge(
      final VerifyResult result, final VerifyPolicy policy, final Clock clock) {
    final LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
    final List<JudgedClause> clauses =
        result.clauses().stream()
            .map(verdict -> {
              final boolean expired =
                  verdict.state() == VerifyState.PENDING
                      && verdict.pending().map(Pending::until).filter(today::isAfter).isPresent();
              return new JudgedClause(
                  verdict, expired ? Outcome.FAIL : policy.outcome(verdict.state()), expired);
            })
            .toList();
    final List<JudgedTest> tests =
        result.tests().stream()
            .map(verdict -> new JudgedTest(verdict, policy.outcome(verdict.state())))
            .toList();
    return new VerifyReport(clauses, tests, result.baselineCanShrink(), today);
  }

  /**
   * Tells whether any verdict fails.
   *
   * @return {@code true} if the build must fail
   */
  public boolean failed() {
    return clauses.stream().anyMatch(c -> c.outcome() == Outcome.FAIL)
        || tests.stream().anyMatch(t -> t.outcome() == Outcome.FAIL);
  }

  /**
   * Counts the verdicts with an outcome, by state, e.g. for the failure message of the build.
   *
   * @param outcome the outcome
   * @return the counts in state order; states without such verdicts are left out
   */
  public SortedMap<VerifyState, Integer> counts(final Outcome outcome) {
    final Map<VerifyState, Integer> counts = new EnumMap<>(VerifyState.class);
    clauses.stream()
        .filter(c -> c.outcome() == outcome)
        .forEach(c -> counts.merge(c.verdict().state(), 1, Integer::sum));
    tests.stream()
        .filter(t -> t.outcome() == outcome)
        .forEach(t -> counts.merge(t.verdict().state(), 1, Integer::sum));
    return new TreeMap<>(counts);
  }
}
