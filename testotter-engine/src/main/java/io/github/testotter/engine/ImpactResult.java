package io.github.testotter.engine;

import java.util.List;

/**
 * Result of {@link TestotterEngine#impact}: in Phase 1 the {@code INPUTS_CHANGED} clauses by cause
 * (LLD §16.4).
 *
 * @param clauses the clauses, specs by path and clauses in spec order
 */
public record ImpactResult(List<ImpactEntry> clauses) {

  /** Copies the list. */
  public ImpactResult {
    clauses = List.copyOf(clauses);
  }

  /**
   * Returns whether the operation failed.
   *
   * @return always false: impact only reports
   */
  public boolean failed() {
    return false;
  }
}
