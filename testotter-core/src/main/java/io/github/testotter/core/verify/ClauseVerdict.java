package io.github.testotter.core.verify;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Pending;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The state of one clause (LLD §12.2, §12.4).
 *
 * @param spec the spec path
 * @param clause the clause ID
 * @param state the state
 * @param tests the IDs of the managed tests that claim the clause, in discovery order
 * @param pending the active pending marker (only when pending is enabled), for the expiry policy
 */
public record ClauseVerdict(
    String spec,
    ClauseId clause,
    VerifyState state,
    List<String> tests,
    Optional<Pending> pending) {
  /** Rejects missing components and copies the list. */
  public ClauseVerdict {
    Objects.requireNonNull(spec, "spec");
    Objects.requireNonNull(clause, "clause");
    Objects.requireNonNull(state, "state");
    tests = List.copyOf(tests);
    Objects.requireNonNull(pending, "pending");
  }
}
