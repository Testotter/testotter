package io.github.testotter.core.project;

import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.LanguageAdapter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * The deterministic migration of a clause rename, shared by {@code lock} and {@code generate} (LLD
 * §12.5): the adapter rewrites the clause ID of the managed test, and the lock entry moves to the
 * new ID with the old ID appended to {@code previousIds} and a new {@code testHash}.
 */
public final class RenameMigration {

  private RenameMigration() {}

  /**
   * Rewrites the clause ID of a managed test in its file.
   *
   * @param adapter the language adapter
   * @param test the test of the old clause ID
   * @param newId the new clause ID
   * @throws UncheckedIOException if the file cannot be written
   */
  public static void rewrite(
      final LanguageAdapter adapter, final DiscoveredTest test, final ClauseId newId) {
    final String text = adapter.renameClause(test, newId);
    try {
      Files.writeString(test.file(), text, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot write " + test.file(), e);
    }
  }

  /**
   * Returns the lock entry of a renamed clause: the old entry with the old ID appended to {@code
   * previousIds} and the test's new hash; provenance, hashes and {@code assertedThenSteps} stay.
   *
   * @param old the entry under the old ID
   * @param oldId the old ID
   * @param testHash the hash of the rewritten test
   * @return the entry under the new ID
   */
  public static LockEntry migrated(
      final LockEntry old, final ClauseId oldId, final String testHash) {
    final List<ClauseId> previousIds = new ArrayList<>(old.previousIds());
    previousIds.add(oldId);
    return new LockEntry(
        old.clauseHash(),
        old.inputsHash(),
        old.test(),
        testHash,
        old.assertedThenSteps(),
        previousIds,
        old.provenance(),
        old.review());
  }
}
