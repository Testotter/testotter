package io.github.testotter.core.verify;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * The outcome of every state (LLD §12.3). {@code PENDING} has the outcome only through its {@code
 * until} date; after it, a pending clause fails ({@link VerifyReport}).
 *
 * @param outcomes the outcome of every state
 */
public record VerifyPolicy(Map<VerifyState, Outcome> outcomes) {

  /** Rejects missing components and states without an outcome, and copies the map. */
  public VerifyPolicy {
    final Map<VerifyState, Outcome> copy = new EnumMap<>(VerifyState.class);
    copy.putAll(Objects.requireNonNull(outcomes, "outcomes"));
    for (final VerifyState state : VerifyState.values()) {
      if (copy.get(state) == null) {
        throw new IllegalArgumentException("no outcome for " + state);
      }
    }
    outcomes = Map.copyOf(copy);
  }

  /**
   * The default policy: {@code IN_SYNC}, {@code EXEMPT} and {@code PENDING} pass, {@code
   * INPUTS_CHANGED} and {@code ORPHAN_BASELINE} warn, every other state fails.
   *
   * @return the default policy
   */
  public static VerifyPolicy defaults() {
    final Map<VerifyState, Outcome> outcomes = new EnumMap<>(VerifyState.class);
    for (final VerifyState state : VerifyState.values()) {
      outcomes.put(state, Outcome.FAIL);
    }
    outcomes.put(VerifyState.IN_SYNC, Outcome.PASS);
    outcomes.put(VerifyState.EXEMPT, Outcome.PASS);
    outcomes.put(VerifyState.PENDING, Outcome.PASS);
    outcomes.put(VerifyState.INPUTS_CHANGED, Outcome.WARN);
    outcomes.put(VerifyState.ORPHAN_BASELINE, Outcome.WARN);
    return new VerifyPolicy(outcomes);
  }

  /**
   * Returns a copy with one state's outcome replaced, e.g. {@code verify.inputsChanged: fail} or
   * {@code orphans.failOnNew: false} ({@code ORPHAN_NEW} → {@code WARN}).
   *
   * @param state the state
   * @param outcome its new outcome
   * @return the new policy
   */
  public VerifyPolicy with(final VerifyState state, final Outcome outcome) {
    final Map<VerifyState, Outcome> copy = new EnumMap<>(outcomes);
    copy.put(Objects.requireNonNull(state, "state"), Objects.requireNonNull(outcome, "outcome"));
    return new VerifyPolicy(copy);
  }

  /**
   * Returns the outcome of a state.
   *
   * @param state the state
   * @return its outcome
   */
  public Outcome outcome(final VerifyState state) {
    return outcomes.get(state);
  }
}
