package io.github.testotter.engine;

import io.github.testotter.model.ClauseId;
import java.util.Objects;
import java.util.Optional;

/**
 * Options of {@link TestotterEngine#lock}.
 *
 * @param spec the spec path, relative to the project, with {@code /}
 * @param clause the clause to lock; empty to lock every clause of the spec
 */
public record LockOptions(String spec, Optional<ClauseId> clause) {

  /** Rejects missing components. */
  public LockOptions {
    Objects.requireNonNull(spec, "spec");
    Objects.requireNonNull(clause, "clause");
  }
}
