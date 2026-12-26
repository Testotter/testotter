package io.github.testotter.core.lock;

import io.github.testotter.model.ClauseId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The lock record of one clause (LLD §11.1).
 *
 * @param clauseHash the {@code clauseHash} of the clause the test was generated for
 * @param inputsHash the {@code inputsHash} at generation (LLD §8)
 * @param test the test ID {@code fully.qualified.Class#method}
 * @param testHash the {@code testHash} of the test method
 * @param assertedThenSteps the clause-relative numbers of the {@code Then} steps the test asserts
 * @param previousIds clause IDs this entry was migrated from (LLD §12.5)
 * @param provenance how the test was produced
 * @param review the Phase 2 review, if any
 */
public record LockEntry(
    String clauseHash,
    String inputsHash,
    String test,
    String testHash,
    List<Integer> assertedThenSteps,
    List<ClauseId> previousIds,
    Provenance provenance,
    Optional<Review> review) {

  /** Rejects missing components and copies the lists. */
  public LockEntry {
    Objects.requireNonNull(clauseHash, "clauseHash");
    Objects.requireNonNull(inputsHash, "inputsHash");
    Objects.requireNonNull(test, "test");
    Objects.requireNonNull(testHash, "testHash");
    assertedThenSteps = List.copyOf(assertedThenSteps);
    previousIds = List.copyOf(previousIds);
    Objects.requireNonNull(provenance, "provenance");
    Objects.requireNonNull(review, "review");
  }
}
