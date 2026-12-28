package io.github.testotter.generate.plan;

import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.util.Objects;

/**
 * A managed test whose clause is no longer in the spec ({@code CLAUSE_REMOVED}, LLD §10.6).
 *
 * @param clause the removed clause ID
 * @param test the test to delete
 */
public record PlannedRemoval(ClauseId clause, DiscoveredTest test) {
  /** Rejects missing components. */
  public PlannedRemoval {
    Objects.requireNonNull(clause, "clause");
    Objects.requireNonNull(test, "test");
  }
}
