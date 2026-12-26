package io.github.testotter.spi.lang;

import java.util.List;
import java.util.Objects;

/**
 * Result of {@link LanguageAdapter#discoverTests}: the test methods and the problems found in the
 * Testotter annotations of the test code (LLD §9.1, §9.2).
 *
 * @param tests the test methods, by source root, then file path, then source order
 * @param problems the annotation problems, in the same order
 */
public record TestDiscovery(List<DiscoveredTest> tests, List<DiscoveryProblem> problems) {
  /** Rejects missing components and copies the collections. */
  public TestDiscovery {
    tests = List.copyOf(Objects.requireNonNull(tests, "tests"));
    problems = List.copyOf(Objects.requireNonNull(problems, "problems"));
  }
}
