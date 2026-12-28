package io.github.testotter.generate.plan;

import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.Clause;
import io.github.testotter.model.Pending;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.util.Objects;
import java.util.Optional;

/**
 * A clause to generate (LLD §10.1).
 *
 * @param clause the clause
 * @param state its verifier state: {@code MISSING_TEST}, {@code SPEC_CHANGED}, {@code
 *     INPUTS_CHANGED}, {@code TEST_EDITED} (with {@code --force}) or {@code PENDING} (with {@code
 *     --tdd})
 * @param test the managed test that claims it, if any
 * @param pending its active pending marker (LLD §5.5), if any
 */
public record PlannedClause(
    Clause clause, VerifyState state, Optional<DiscoveredTest> test, Optional<Pending> pending) {
  /** Rejects missing components. */
  public PlannedClause {
    Objects.requireNonNull(clause, "clause");
    Objects.requireNonNull(state, "state");
    Objects.requireNonNull(test, "test");
    Objects.requireNonNull(pending, "pending");
  }
}
