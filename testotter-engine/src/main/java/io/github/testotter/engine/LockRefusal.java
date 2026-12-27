package io.github.testotter.engine;

import io.github.testotter.model.ClauseId;
import java.util.Objects;

/**
 * A clause {@link TestotterEngine#lock} refuses to lock.
 *
 * @param clause the clause
 * @param reason why, shown to the user
 */
public record LockRefusal(ClauseId clause, String reason) {

  /** Rejects missing components. */
  public LockRefusal {
    Objects.requireNonNull(clause, "clause");
    Objects.requireNonNull(reason, "reason");
  }
}
