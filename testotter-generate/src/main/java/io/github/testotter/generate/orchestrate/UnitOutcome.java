package io.github.testotter.generate.orchestrate;

import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.generate.prompt.Question;
import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.generate.ClauseResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What the validation loop made of one unit (LLD §10.5).
 *
 * @param unit the unit, with the targets it was allowed to generate
 * @param results one result per target clause
 * @param accepted the validated answer, if every target was accepted
 * @param questions the agent's questions, for an ambiguous unit
 * @param feedback the problems of the last attempt, for a failed unit
 * @param attempts the agent calls made
 * @param usage the usage of those calls
 * @param timings the time spent per phase
 * @param write the managed class to write: the accepted class, else the deterministic edits
 * @param resolved the clauses relocked after their pending marker was removed, without an agent
 */
public record UnitOutcome(
    GenerationUnit unit,
    List<ClauseResult> results,
    Optional<AcceptedUnit> accepted,
    List<Question> questions,
    List<String> feedback,
    int attempts,
    Usage usage,
    Timings timings,
    Optional<MergedFile> write,
    List<ClauseId> resolved) {

  /** Rejects missing components and copies the lists. */
  public UnitOutcome {
    Objects.requireNonNull(unit, "unit");
    results = List.copyOf(results);
    Objects.requireNonNull(accepted, "accepted");
    questions = List.copyOf(questions);
    feedback = List.copyOf(feedback);
    Objects.requireNonNull(usage, "usage");
    Objects.requireNonNull(timings, "timings");
    Objects.requireNonNull(write, "write");
    resolved = List.copyOf(resolved);
  }

  /**
   * The outcome of a unit that makes no agent call: its deterministic edits only.
   *
   * @param prepared the unit after its deterministic edits
   * @param results the results of its targets
   * @param feedback why the unit ended, if it was blocked
   * @param timings the time spent per phase
   * @return the outcome
   */
  static UnitOutcome withoutAgent(
      final Prepared prepared,
      final List<ClauseResult> results,
      final List<String> feedback,
      final Timings timings) {
    final List<ClauseResult> all = new ArrayList<>(prepared.results());
    all.addAll(results);
    return new UnitOutcome(
        prepared.unit(),
        all,
        Optional.empty(),
        List.of(),
        feedback,
        0,
        Usage.ZERO,
        timings,
        prepared.write(),
        prepared.resolved());
  }
}
