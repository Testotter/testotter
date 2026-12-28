package io.github.testotter.generate;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * The limits of a generation run, from {@code agent.budget} (LLD §10.8).
 *
 * @param maxCostUsd the maximum cost in US dollars
 * @param maxTokens the maximum number of input plus output tokens
 * @param maxClauses the maximum number of clauses to generate
 */
public record Budget(BigDecimal maxCostUsd, long maxTokens, int maxClauses) {
  /** Rejects a missing or negative cost and non-positive limits. */
  public Budget {
    Objects.requireNonNull(maxCostUsd, "maxCostUsd");
    if (maxCostUsd.signum() < 0) {
      throw new IllegalArgumentException("maxCostUsd must not be negative");
    }
    if (maxTokens < 1 || maxClauses < 1) {
      throw new IllegalArgumentException("maxTokens and maxClauses must be at least 1");
    }
  }
}
