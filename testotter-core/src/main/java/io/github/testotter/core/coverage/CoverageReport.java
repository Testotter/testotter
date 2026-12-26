package io.github.testotter.core.coverage;

import java.util.List;
import java.util.Objects;

/**
 * The coverage of every clause (LLD §11.3, §13).
 *
 * @param clauses one entry per clause: specs by path, clauses in spec order
 */
public record CoverageReport(List<ClauseCoverage> clauses) {

  /** Copies the list. */
  public CoverageReport {
    clauses = List.copyOf(Objects.requireNonNull(clauses, "clauses"));
  }

  /**
   * Counts the clauses at a level.
   *
   * @param level the level
   * @return the number of clauses at exactly that level
   */
  public int count(final CoverageLevel level) {
    return (int) clauses.stream().filter(clause -> clause.level() == level).count();
  }

  /**
   * Returns the share of clauses at {@code L2} or {@code L3}.
   *
   * @return the ratio; {@code 1.0} without clauses
   */
  public double passingRatio() {
    return ratio((int) clauses.stream().filter(clause -> clause.level().passing()).count());
  }

  /**
   * Returns the share of clauses at {@code L3}.
   *
   * @return the ratio; {@code 1.0} without clauses
   */
  public double strongRatio() {
    return ratio(count(CoverageLevel.L3));
  }

  private double ratio(final int count) {
    return clauses.isEmpty() ? 1.0 : (double) count / clauses.size();
  }
}
