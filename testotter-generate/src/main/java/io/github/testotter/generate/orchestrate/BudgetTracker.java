package io.github.testotter.generate.orchestrate;

import io.github.testotter.generate.Budget;
import io.github.testotter.spi.agent.Usage;
import java.math.BigDecimal;
import java.util.Optional;

/**
 * What a run has spent of its budget (LLD §10.8). Before each agent call the input tokens are
 * estimated as {@code ⌈chars / 3.5⌉}; a call whose estimate exceeds the remaining tokens, or any
 * call after the cost limit is reached, is not made. Clauses are counted when a unit takes them.
 */
final class BudgetTracker {

  private final Budget budget;
  private long tokens;
  private BigDecimal cost = BigDecimal.ZERO;
  private int clauses;
  private long inputTokens;
  private long outputTokens;
  private Optional<String> stopped = Optional.empty();

  BudgetTracker(final Budget budget) {
    this.budget = budget;
  }

  /** The input tokens of a prompt of {@code chars} characters: {@code ⌈chars / 3.5⌉}. */
  static long estimate(final long chars) {
    return (chars * 2 + 6) / 7;
  }

  /** How many of {@code wanted} clauses the run may still generate; takes them. */
  int takeClauses(final int wanted) {
    final int granted = Math.max(0, Math.min(wanted, budget.maxClauses() - clauses));
    clauses += granted;
    return granted;
  }

  /**
   * The reason a prompt of {@code chars} characters cannot be sent, if it cannot; the first refusal
   * stops the run ({@link #stopped}).
   */
  Optional<String> refusal(final long chars) {
    stopped = stopped.or(() -> limit(chars));
    return stopped;
  }

  /** The reason of the refusal that stopped the run, if one did. */
  Optional<String> stopped() {
    return stopped;
  }

  private Optional<String> limit(final long chars) {
    if (cost.compareTo(budget.maxCostUsd()) >= 0) {
      return Optional.of("budget: agent.budget.maxCostUsd " + budget.maxCostUsd() + " reached");
    }
    if (tokens + estimate(chars) > budget.maxTokens()) {
      return Optional.of(
          "budget: agent.budget.maxTokens " + budget.maxTokens() + " would be exceeded");
    }
    return Optional.empty();
  }

  /** The output token limit of the next call of a prompt of {@code chars} characters. */
  int maxOutputTokens(final long chars) {
    final long left = budget.maxTokens() - tokens - estimate(chars);
    return (int) Math.max(1, Math.min(GenerationSettings.MAX_OUTPUT_TOKENS, left));
  }

  /** The reason no further clause can be generated, once the clause limit is reached. */
  String clauseRefusal() {
    return "budget: agent.budget.maxClauses " + budget.maxClauses() + " reached";
  }

  void spend(final Usage usage) {
    inputTokens += usage.inputTokens();
    outputTokens += usage.outputTokens();
    tokens += usage.inputTokens() + usage.outputTokens();
    cost = cost.add(usage.costUsd());
  }

  Usage spent() {
    return new Usage(inputTokens, outputTokens, cost);
  }
}
