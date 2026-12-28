package io.github.testotter.engine;

import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import java.util.List;
import java.util.Objects;

/**
 * Result of {@link TestotterEngine#generate} (LLD §25.1).
 *
 * @param clauses the result of every planned clause, as in {@code report.json}
 * @param usage the tokens and cost of the run
 * @param strict whether the run was strict
 * @param json {@code report.json} (LLD §10.7)
 */
public record GenerateResult(List<ClauseResult> clauses, Usage usage, boolean strict, String json) {

  /** The detail prefix of a clause the budget skipped (LLD §10.5). */
  private static final String BUDGET = "budget";

  /** Copies the list. */
  public GenerateResult {
    clauses = List.copyOf(clauses);
    Objects.requireNonNull(usage, "usage");
    Objects.requireNonNull(json, "json");
  }

  /**
   * Returns whether a strict run left work undone: a clause that is ambiguous, failed or blocked by
   * policy, or that the budget skipped. A run that is not strict never fails.
   *
   * @return true if the run was strict and a clause was not generated
   */
  public boolean failed() {
    return strict && clauses.stream().anyMatch(GenerateResult::undone);
  }

  /**
   * Counts the clauses with a status.
   *
   * @param status the status
   * @return the number of clauses
   */
  public long count(final ClauseStatus status) {
    return clauses.stream().filter(clause -> clause.status() == status).count();
  }

  private static boolean undone(final ClauseResult clause) {
    return switch (clause.status()) {
      case AMBIGUOUS, FAILED, BLOCKED_BY_POLICY -> true;
      case SKIPPED -> clause.detail().filter(detail -> detail.startsWith(BUDGET)).isPresent();
      case ACCEPTED -> false;
    };
  }
}
