package io.github.testotter.engine;

import io.github.testotter.model.ClauseId;
import java.util.List;
import java.util.Objects;

/**
 * Result of {@link TestotterEngine#lock}. Locking is all or nothing: if any clause is refused,
 * nothing is written.
 *
 * @param spec the spec path
 * @param locked the locked clauses, in spec order; empty if a clause was refused
 * @param refused the refused clauses, in spec order
 */
public record LockResult(String spec, List<ClauseId> locked, List<LockRefusal> refused) {

  /** Copies the lists. */
  public LockResult {
    Objects.requireNonNull(spec, "spec");
    locked = List.copyOf(locked);
    refused = List.copyOf(refused);
  }

  /**
   * Returns whether a clause was refused.
   *
   * @return true if nothing was written because a clause was refused
   */
  public boolean failed() {
    return !refused.isEmpty();
  }
}
