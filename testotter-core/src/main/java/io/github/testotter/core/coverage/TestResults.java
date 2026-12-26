package io.github.testotter.core.coverage;

import io.github.testotter.spi.lang.TestStatus;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Test results of a build (LLD §13).
 *
 * @param statuses the aggregated status per test ID, sorted by test ID; a test that is not in any
 *     report has no entry
 * @param missingDirectories the report directories that do not exist
 */
public record TestResults(Map<String, TestStatus> statuses, List<Path> missingDirectories) {

  /** Copies the map (sorted by test ID) and the list. */
  public TestResults {
    statuses = Collections.unmodifiableMap(new TreeMap<>(statuses));
    missingDirectories = List.copyOf(missingDirectories);
  }

  /**
   * Looks up the status of a test.
   *
   * @param testId the test ID, such as {@code com.acme.FooSpecTest#bar}
   * @return the status, or empty if the test did not run
   */
  public Optional<TestStatus> status(final String testId) {
    return Optional.ofNullable(statuses.get(Objects.requireNonNull(testId, "testId")));
  }
}
