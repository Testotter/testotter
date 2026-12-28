package io.github.testotter.spi.lang;

import io.github.testotter.model.ClauseId;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The merged managed test class (LLD §10.6; generation only).
 *
 * @param source the formatted source, empty when no clause method is left and the file is deleted
 * @param fixtureChanged whether the members that are not clause methods were taken from the
 *     generated class because the agent changed them
 * @param tests the test ID of every clause method of the merged class, by clause
 * @param problems why the generated class cannot be merged, for the agent; empty on success
 */
public record MergeResult(
    Optional<String> source,
    boolean fixtureChanged,
    Map<ClauseId, String> tests,
    List<String> problems) {

  /** Rejects missing components and copies the collections. */
  public MergeResult {
    Objects.requireNonNull(source, "source");
    tests = Map.copyOf(tests);
    problems = List.copyOf(problems);
  }
}
