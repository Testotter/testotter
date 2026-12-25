package io.github.testotter.spi.agent;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Token usage and cost of an agent call (LLD §10.8, §14).
 *
 * @param inputTokens input tokens
 * @param outputTokens output tokens
 * @param costUsd cost in US dollars
 */
public record Usage(long inputTokens, long outputTokens, BigDecimal costUsd) {

  /** No usage. */
  public static final Usage ZERO = new Usage(0, 0, BigDecimal.ZERO);

  /** Rejects negative values. */
  public Usage {
    Objects.requireNonNull(costUsd, "costUsd");
    if (inputTokens < 0 || outputTokens < 0 || costUsd.signum() < 0) {
      throw new IllegalArgumentException("usage must not be negative");
    }
  }
}
