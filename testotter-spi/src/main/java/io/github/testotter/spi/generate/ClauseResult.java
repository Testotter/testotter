package io.github.testotter.spi.generate;

import io.github.testotter.model.ClauseId;
import java.util.Objects;
import java.util.Optional;

/**
 * Generation outcome of one clause (LLD §10.7).
 *
 * @param specPath the spec path
 * @param clause the clause
 * @param status the outcome
 * @param detail questions, notes or the last validation feedback
 */
public record ClauseResult(
    String specPath, ClauseId clause, ClauseStatus status, Optional<String> detail) {
  /** Rejects missing components and copies the collections. */
  public ClauseResult {
    Objects.requireNonNull(specPath, "specPath");
    Objects.requireNonNull(clause, "clause");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(detail, "detail");
  }
}
