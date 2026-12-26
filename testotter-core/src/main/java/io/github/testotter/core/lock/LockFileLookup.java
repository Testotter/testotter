package io.github.testotter.core.lock;

import io.github.testotter.core.lint.LockLookup;
import io.github.testotter.model.ClauseId;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** The lint {@link LockLookup} backed by lock files; each file is read once. Not thread-safe. */
public final class LockFileLookup implements LockLookup {

  private final LockStore store;
  private final Map<String, Optional<LockFile>> cache = new HashMap<>();

  /**
   * Creates a lookup.
   *
   * @param store the lock store of the project
   */
  public LockFileLookup(final LockStore store) {
    this.store = store;
  }

  @Override
  public Set<ClauseId> keys(final String specPath) {
    return lock(specPath).map(lock -> Set.copyOf(lock.clauses().keySet())).orElse(Set.of());
  }

  @Override
  public Set<ClauseId> previousIds(final String specPath, final ClauseId key) {
    return lock(specPath)
        .map(lock -> lock.clauses().get(key))
        .map(entry -> Set.copyOf(entry.previousIds()))
        .orElse(Set.of());
  }

  private Optional<LockFile> lock(final String specPath) {
    return cache.computeIfAbsent(specPath, store::read);
  }
}
