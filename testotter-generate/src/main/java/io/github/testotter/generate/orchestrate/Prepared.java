package io.github.testotter.generate.orchestrate;

import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.generate.ClauseResult;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A unit after its deterministic edits, which need no agent call (LLD §5.5, §10.6): removed clauses
 * lose their methods and resolved pending clauses their {@code @TestotterPending}.
 *
 * @param unit the unit with the targets left for the agent
 * @param existing the managed class after the edits, empty if it does not exist
 * @param write the class to write if the agent writes nothing, empty if nothing changed
 * @param resolved the clauses whose pending marker was removed and whose test passes
 * @param results the results of the resolved clauses
 */
record Prepared(
    GenerationUnit unit,
    Optional<String> existing,
    Optional<MergedFile> write,
    List<ClauseId> resolved,
    List<ClauseResult> results) {

  Prepared {
    Objects.requireNonNull(unit, "unit");
    Objects.requireNonNull(existing, "existing");
    Objects.requireNonNull(write, "write");
    resolved = List.copyOf(resolved);
    results = List.copyOf(results);
  }

  /** The same edits for a unit with fewer targets. */
  Prepared withUnit(final GenerationUnit cut) {
    return new Prepared(cut, existing, write, resolved, results);
  }
}
