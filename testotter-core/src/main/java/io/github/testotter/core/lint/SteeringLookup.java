package io.github.testotter.core.lint;

/** Answers whether a steering rule set exists in any layer (TOL011; steering resolver, §7.2). */
@FunctionalInterface
public interface SteeringLookup {

  /**
   * Returns whether a rule set is defined.
   *
   * @param ruleSetId rule-set ID, e.g. {@code assertj}
   * @return true if any steering layer defines it
   */
  boolean isDefined(String ruleSetId);
}
