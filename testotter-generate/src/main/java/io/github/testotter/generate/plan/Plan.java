package io.github.testotter.generate.plan;

import io.github.testotter.spi.generate.ClauseResult;
import java.util.List;

/**
 * The result of planning (LLD §10.1).
 *
 * @param units one unit per spec with work, by spec path
 * @param skipped selected clauses the run does not handle, with the reason, by spec path and clause
 *     ID; their status is {@code SKIPPED}
 */
public record Plan(List<GenerationUnit> units, List<ClauseResult> skipped) {
  /** Copies the collections. */
  public Plan {
    units = List.copyOf(units);
    skipped = List.copyOf(skipped);
  }
}
