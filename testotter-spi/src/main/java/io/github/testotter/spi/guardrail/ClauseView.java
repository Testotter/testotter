package io.github.testotter.spi.guardrail;

import io.github.testotter.model.Clause;
import io.github.testotter.model.Level;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Read-only view of the clause a generated method implements (LLD §23.4).
 *
 * @param specPath the spec path
 * @param level the spec level
 * @param clause the clause
 * @param assertedThenSteps the {@code Then} step indexes the agent says it asserts (LLD §10.3)
 * @param allowedTypes the fully qualified names of the production and support types a test may
 *     reference: the subject, or the driver and probes, and the support index (G010, LLD §10.4)
 */
public record ClauseView(
    String specPath,
    Level level,
    Clause clause,
    List<Integer> assertedThenSteps,
    Set<String> allowedTypes) {
  /** Rejects missing components and copies the collections. */
  public ClauseView {
    Objects.requireNonNull(specPath, "specPath");
    Objects.requireNonNull(level, "level");
    Objects.requireNonNull(clause, "clause");
    assertedThenSteps = List.copyOf(assertedThenSteps);
    allowedTypes = Set.copyOf(allowedTypes);
  }
}
