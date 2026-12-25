package io.github.testotter.spi.generate;

import io.github.testotter.spi.agent.Usage;
import java.util.List;
import java.util.Objects;

/**
 * Outcome of a generation operation (LLD §10.7).
 *
 * @param clauses one result per planned clause
 * @param usage the total usage of all agent calls
 */
public record GenerateResult(List<ClauseResult> clauses, Usage usage) {

  /** Copies the results and rejects missing usage. */
  public GenerateResult {
    clauses = List.copyOf(clauses);
    Objects.requireNonNull(usage, "usage");
  }
}
