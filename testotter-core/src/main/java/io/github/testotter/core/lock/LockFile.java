package io.github.testotter.core.lock;

import io.github.testotter.model.ClauseId;
import java.util.Collections;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * The lock file of one spec, {@code testotter/locks/<spec path>.lock.json} (LLD §11.1).
 *
 * @param spec the repo-relative spec path with {@code /} separators
 * @param testClass the managed test class
 * @param fixtureHash the {@code fixtureHash} of the managed test class (LLD §9.3)
 * @param clauses the entries by clause ID, sorted by ID
 */
public record LockFile(
    String spec, String testClass, String fixtureHash, SortedMap<ClauseId, LockEntry> clauses) {

  /** Format version written as {@code testotterLock}. */
  public static final int FORMAT = 1;

  /** Rejects missing components and copies the entries into an unmodifiable sorted map. */
  public LockFile {
    Objects.requireNonNull(spec, "spec");
    Objects.requireNonNull(testClass, "testClass");
    Objects.requireNonNull(fixtureHash, "fixtureHash");
    clauses = sorted(clauses);
  }

  /**
   * Creates a lock file from entries in any order.
   *
   * @param spec the repo-relative spec path
   * @param testClass the managed test class
   * @param fixtureHash the {@code fixtureHash}
   * @param clauses the entries by clause ID
   * @return the lock file
   */
  public static LockFile of(
      final String spec,
      final String testClass,
      final String fixtureHash,
      final Map<ClauseId, LockEntry> clauses) {
    return new LockFile(spec, testClass, fixtureHash, sorted(clauses));
  }

  private static SortedMap<ClauseId, LockEntry> sorted(final Map<ClauseId, LockEntry> clauses) {
    final SortedMap<ClauseId, LockEntry> copy =
        new TreeMap<>(Comparator.comparing(ClauseId::value));
    clauses.forEach((id, entry) ->
        copy.put(Objects.requireNonNull(id, "clause ID"), Objects.requireNonNull(entry, "entry")));
    return Collections.unmodifiableSortedMap(copy);
  }
}
