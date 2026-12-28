package io.github.testotter.generate.orchestrate;

import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.generate.prompt.Question;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.generate.ClauseResult;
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
 */
public record UnitOutcome(
    GenerationUnit unit,
    List<ClauseResult> results,
    Optional<AcceptedUnit> accepted,
    List<Question> questions,
    List<String> feedback,
    int attempts,
    Usage usage,
    Timings timings) {

  /** Rejects missing components and copies the lists. */
  public UnitOutcome {
    Objects.requireNonNull(unit, "unit");
    results = List.copyOf(results);
    Objects.requireNonNull(accepted, "accepted");
    questions = List.copyOf(questions);
    feedback = List.copyOf(feedback);
    Objects.requireNonNull(usage, "usage");
    Objects.requireNonNull(timings, "timings");
  }

  /**
   * The outcome of a unit that needs no agent call: only removals and renames.
   *
   * @param unit the unit
   * @return the outcome without results
   */
  public static UnitOutcome withoutAgent(final GenerationUnit unit) {
    return new UnitOutcome(
        unit, List.of(), Optional.empty(), List.of(), List.of(), 0, Usage.ZERO, Timings.ZERO);
  }
}
