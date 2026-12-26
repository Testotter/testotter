package io.github.testotter.core.verify;

import io.github.testotter.model.ClauseId;
import java.util.Objects;
import java.util.Optional;

/**
 * The state of a test that is not reported through its clause (LLD §12.2): a managed test of no
 * clause of its spec, of a class without a valid spec, or a hand-written test.
 *
 * @param test the test ID
 * @param state the state
 * @param managed whether the test is in managed sources
 * @param spec the {@code @TestotterSpec} of its class
 * @param clause the {@code @TestotterClause} of the method
 */
public record TestVerdict(
    String test,
    VerifyState state,
    boolean managed,
    Optional<String> spec,
    Optional<ClauseId> clause) {
  /** Rejects missing components. */
  public TestVerdict {
    Objects.requireNonNull(test, "test");
    Objects.requireNonNull(state, "state");
    Objects.requireNonNull(spec, "spec");
    Objects.requireNonNull(clause, "clause");
  }
}
