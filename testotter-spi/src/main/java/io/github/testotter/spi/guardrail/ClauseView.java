package io.github.testotter.spi.guardrail;

import io.github.testotter.model.Clause;
import io.github.testotter.model.Level;
import java.util.List;
import java.util.Objects;

/**
 * Read-only view of the clause a generated method implements (LLD §23.4).
 *
 * @param specPath the spec path
 * @param level the spec level
 * @param clause the clause
 * @param assertedThenSteps the {@code Then} step indexes the agent says it asserts (LLD §10.3)
 */
public record ClauseView(
    String specPath, Level level, Clause clause, List<Integer> assertedThenSteps) {
  /** Rejects missing components and copies the collections. */
  public ClauseView {
    Objects.requireNonNull(specPath, "specPath");
    Objects.requireNonNull(level, "level");
    Objects.requireNonNull(clause, "clause");
    assertedThenSteps = List.copyOf(assertedThenSteps);
  }
}
