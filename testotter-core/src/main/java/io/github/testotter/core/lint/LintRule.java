package io.github.testotter.core.lint;

import java.util.List;

/** One lint rule (LLD §6). */
public interface LintRule {

  /**
   * Returns the rule code.
   *
   * @return e.g. {@code TOL001}
   */
  String id();

  /**
   * Returns the severity of the rule's findings.
   *
   * @return error or warning
   */
  Severity severity();

  /**
   * Checks the specs of a module.
   *
   * @param specs the specs
   * @param context the lookups
   * @return the findings, in any order
   */
  List<LintFinding> check(SpecSet specs, LintContext context);
}
