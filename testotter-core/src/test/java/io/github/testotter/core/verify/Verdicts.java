package io.github.testotter.core.verify;

import io.github.testotter.model.ClauseId;
import java.util.Optional;

/** Reads single states from a {@link VerifyResult}. */
final class Verdicts {

  private Verdicts() {}

  static VerifyState state(final VerifyResult result, final ClauseId clause) {
    return result.clauses().stream()
        .filter(verdict -> verdict.clause().equals(clause))
        .findFirst()
        .orElseThrow()
        .state();
  }

  static Optional<VerifyState> testState(final VerifyResult result, final String test) {
    return result.tests().stream()
        .filter(verdict -> verdict.test().equals(test))
        .map(TestVerdict::state)
        .findFirst();
  }
}
