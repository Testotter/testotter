package io.github.testotter.core.lint;

import io.github.testotter.model.ClauseId;
import java.util.Set;

/** Answers questions about a spec's lock file (TOL007, TOL012; lock store, §11.1). */
public interface LockLookup {

  /**
   * Returns the clause IDs that have a lock entry.
   *
   * @param specPath repo-relative spec path
   * @return the lock keys, empty if the spec has no lock file
   */
  Set<ClauseId> keys(String specPath);

  /**
   * Returns the IDs a lock entry was migrated from.
   *
   * @param specPath repo-relative spec path
   * @param key a lock key
   * @return the entry's {@code previousIds}, empty if the entry does not exist
   */
  Set<ClauseId> previousIds(String specPath, ClauseId key);
}
