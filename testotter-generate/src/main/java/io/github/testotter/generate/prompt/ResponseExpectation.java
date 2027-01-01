package io.github.testotter.generate.prompt;

import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * What a valid answer must match (LLD §10.3).
 *
 * @param testClass the planned test class
 * @param targets the clauses to implement
 * @param methodNames the test method name each target clause must have; a clause without one may
 *     have any name (T10.10)
 */
public record ResponseExpectation(
    String testClass, List<Clause> targets, Map<ClauseId, String> methodNames) {
  /** Rejects missing components and copies the collections. */
  public ResponseExpectation {
    Objects.requireNonNull(testClass, "testClass");
    targets = List.copyOf(targets);
    methodNames = Map.copyOf(methodNames);
  }

  /**
   * An expectation without method names.
   *
   * @param testClass the planned test class
   * @param targets the clauses to implement
   */
  public ResponseExpectation(final String testClass, final List<Clause> targets) {
    this(testClass, targets, Map.of());
  }
}
