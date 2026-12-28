package io.github.testotter.generate.orchestrate;

import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.generate.ClauseResult;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * The outcome of every unit of a run, before anything is written (LLD §10.5).
 *
 * @param units the units in plan order
 * @param skipped the clauses the planner skipped, then those of units not attempted
 * @param usage the total usage of the run's agent calls
 */
public record OrchestrationResult(
    List<UnitOutcome> units, List<ClauseResult> skipped, Usage usage) {

  /** Rejects missing components and copies the lists. */
  public OrchestrationResult {
    units = List.copyOf(units);
    skipped = List.copyOf(skipped);
    Objects.requireNonNull(usage, "usage");
  }

  /**
   * Returns every clause result, by spec path, then clause ID.
   *
   * @return the results of the units and the skipped clauses
   */
  public List<ClauseResult> clauses() {
    final List<ClauseResult> all = new ArrayList<>(skipped);
    units.forEach(unit -> all.addAll(unit.results()));
    all.sort(
        Comparator.comparing(ClauseResult::specPath)
            .thenComparing(result -> result.clause().value()));
    return List.copyOf(all);
  }
}
