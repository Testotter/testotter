package io.github.testotter.generate.write;

import io.github.testotter.generate.orchestrate.OrchestrationResult;
import io.github.testotter.generate.orchestrate.Timings;
import io.github.testotter.generate.orchestrate.UnitOutcome;
import io.github.testotter.generate.prompt.Question;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * The report of a generation run (LLD §10.7): one row per clause, by spec path and clause ID, the
 * usage and the time spent per phase.
 *
 * @param dryRun whether the run was a dry run
 * @param rows the clauses
 * @param usage the total usage
 * @param timings the time spent per phase over all units
 */
public record GenerateReport(boolean dryRun, List<ReportRow> rows, Usage usage, Timings timings) {

  /** Rejects missing components and copies the rows. */
  public GenerateReport {
    rows = List.copyOf(rows);
    Objects.requireNonNull(usage, "usage");
    Objects.requireNonNull(timings, "timings");
  }

  /**
   * Builds the report of a run.
   *
   * @param dryRun whether the run was a dry run
   * @param renamed the results of the migrated renames
   * @param result the outcome of every unit
   * @return the report
   */
  public static GenerateReport of(
      final boolean dryRun, final List<ClauseResult> renamed, final OrchestrationResult result) {
    final List<ReportRow> rows = new ArrayList<>();
    renamed.forEach(clause -> rows.add(new ReportRow(clause, 0, List.of(), List.of(), false)));
    result
        .skipped()
        .forEach(clause -> rows.add(new ReportRow(clause, 0, List.of(), List.of(), false)));
    Timings timings = Timings.ZERO;
    for (final UnitOutcome unit : result.units()) {
      final boolean fixtureChanged =
          unit.accepted().map(accepted -> accepted.file().fixtureChanged()).orElse(false);
      for (final ClauseResult clause : unit.results()) {
        rows.add(
            new ReportRow(
                clause,
                unit.attempts(),
                unit.questions().stream()
                    .filter(question -> question.clause().equals(clause.clause()))
                    .map(Question::question)
                    .toList(),
                clause.status() == ClauseStatus.FAILED ? unit.feedback() : List.of(),
                fixtureChanged && clause.status() == ClauseStatus.ACCEPTED));
      }
      timings = add(timings, unit.timings());
    }
    rows.sort(
        Comparator.comparing((ReportRow row) -> row.result().specPath())
            .thenComparing(row -> row.result().clause().value()));
    return new GenerateReport(dryRun, rows, result.usage(), timings);
  }

  /**
   * Returns the clause results in report order.
   *
   * @return the results
   */
  public List<ClauseResult> clauses() {
    return rows.stream().map(ReportRow::result).toList();
  }

  /**
   * Counts the clauses with a status.
   *
   * @param status the status
   * @return how many clauses have it
   */
  public long count(final ClauseStatus status) {
    return rows.stream().filter(row -> row.result().status() == status).count();
  }

  /**
   * The summary line, as the CLI prints it (LLD §27).
   *
   * @return {@code <a> accepted, <m> ambiguous, <f> failed, <s> skipped, <b> blocked; <tokens>
   *     tokens, $<cost>}
   */
  public String summary() {
    return count(ClauseStatus.ACCEPTED)
        + " accepted, "
        + count(ClauseStatus.AMBIGUOUS)
        + " ambiguous, "
        + count(ClauseStatus.FAILED)
        + " failed, "
        + count(ClauseStatus.SKIPPED)
        + " skipped, "
        + count(ClauseStatus.BLOCKED_BY_POLICY)
        + " blocked; "
        + (usage.inputTokens() + usage.outputTokens())
        + " tokens, $"
        + usage.costUsd().toPlainString();
  }

  private static Timings add(final Timings a, final Timings b) {
    return new Timings(
        sum(a.context(), b.context()),
        sum(a.agent(), b.agent()),
        sum(a.compile(), b.compile()),
        sum(a.run(), b.run()));
  }

  private static Duration sum(final Duration a, final Duration b) {
    return a.plus(b);
  }
}
