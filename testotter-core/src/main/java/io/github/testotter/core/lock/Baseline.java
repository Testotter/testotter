package io.github.testotter.core.lock;

import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.Objects;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * Hand-written tests accepted when Testotter was adopted (LLD §11.2); they are not reported as
 * orphans.
 *
 * @param createdAt when the baseline was created
 * @param tests test IDs {@code fully.qualified.Class#method}, sorted and without duplicates
 */
public record Baseline(Instant createdAt, SortedSet<String> tests) {

  /** Format version written as {@code testotterBaseline}. */
  public static final int FORMAT = 1;

  /** Rejects missing components and copies the tests into an unmodifiable sorted set. */
  public Baseline {
    Objects.requireNonNull(createdAt, "createdAt");
    tests = sorted(tests);
  }

  /**
   * Creates a baseline from tests in any order.
   *
   * @param createdAt when the baseline was created
   * @param tests the test IDs; duplicates are dropped
   * @return the baseline
   */
  public static Baseline of(final Instant createdAt, final Collection<String> tests) {
    return new Baseline(createdAt, sorted(tests));
  }

  /**
   * Tells whether a test is in the baseline.
   *
   * @param testId the test ID
   * @return {@code true} if the baseline lists it
   */
  public boolean contains(final String testId) {
    return tests.contains(testId);
  }

  private static SortedSet<String> sorted(final Collection<String> tests) {
    final SortedSet<String> copy = new TreeSet<>();
    tests.forEach(test -> copy.add(Objects.requireNonNull(test, "test")));
    return Collections.unmodifiableSortedSet(copy);
  }
}
