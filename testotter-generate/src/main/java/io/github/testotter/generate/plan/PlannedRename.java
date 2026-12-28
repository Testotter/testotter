package io.github.testotter.generate.plan;

import io.github.testotter.model.ClauseId;
import java.util.Objects;

/**
 * A clause rename to migrate ({@code RENAME_PENDING}, LLD §12.5).
 *
 * @param from the old clause ID, still in the lock file
 * @param to the new clause ID
 */
public record PlannedRename(ClauseId from, ClauseId to) {
  /** Rejects missing components. */
  public PlannedRename {
    Objects.requireNonNull(from, "from");
    Objects.requireNonNull(to, "to");
  }
}
