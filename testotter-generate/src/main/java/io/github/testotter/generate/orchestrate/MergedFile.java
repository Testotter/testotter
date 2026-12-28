package io.github.testotter.generate.orchestrate;

import io.github.testotter.model.ClauseId;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * A managed test class as it is written (LLD §10.6).
 *
 * @param file the managed file, relative to the project
 * @param source the formatted source; empty if no clause method is left and the file is deleted
 * @param fixtureChanged whether the agent changed the members that are not clause methods
 * @param tests the test ID of every clause method, by clause
 */
public record MergedFile(
    Path file, Optional<String> source, boolean fixtureChanged, Map<ClauseId, String> tests) {

  /** Rejects missing components and copies the tests. */
  public MergedFile {
    Objects.requireNonNull(file, "file");
    Objects.requireNonNull(source, "source");
    tests = Map.copyOf(tests);
  }
}
