package io.github.testotter.generate.prompt;

import io.github.testotter.model.ClauseId;
import java.util.List;
import java.util.Objects;

/**
 * One entry of {@code clauses} in an agent answer (LLD §10.3).
 *
 * @param id the clause
 * @param method the test method that implements it
 * @param assertedThenSteps the {@code Then} step indexes the method asserts
 */
public record ClauseAnswer(ClauseId id, String method, List<Integer> assertedThenSteps) {
  /** Rejects missing components and copies the list. */
  public ClauseAnswer {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(method, "method");
    assertedThenSteps = List.copyOf(assertedThenSteps);
  }
}
