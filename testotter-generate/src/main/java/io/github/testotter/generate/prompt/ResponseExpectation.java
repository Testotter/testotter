package io.github.testotter.generate.prompt;

import io.github.testotter.model.Clause;
import java.util.List;
import java.util.Objects;

/**
 * What a valid answer must match (LLD §10.3).
 *
 * @param testClass the planned test class
 * @param targets the clauses to implement
 */
public record ResponseExpectation(String testClass, List<Clause> targets) {
  /** Rejects missing components and copies the list. */
  public ResponseExpectation {
    Objects.requireNonNull(testClass, "testClass");
    targets = List.copyOf(targets);
  }
}
