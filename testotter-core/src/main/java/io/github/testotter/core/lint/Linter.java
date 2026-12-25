package io.github.testotter.core.lint;

import java.util.List;
import java.util.Objects;

/** Runs lint rules over a module's specs (LLD §6). */
public final class Linter {

  private final LintContext context;
  private final List<LintRule> rules;

  /**
   * Creates a linter with every built-in rule.
   *
   * @param context the lookups the rules use
   */
  public Linter(final LintContext context) {
    this(context, Rules.builtIn());
  }

  /**
   * Creates a linter with the given rules.
   *
   * @param context the lookups the rules use
   * @param rules the rules to run
   */
  public Linter(final LintContext context, final List<LintRule> rules) {
    this.context = Objects.requireNonNull(context, "context");
    this.rules = List.copyOf(rules);
  }

  /**
   * Lints the specs.
   *
   * @param specs the specs of one module
   * @return the findings ordered by path, line and rule ID
   */
  public List<LintFinding> lint(final SpecSet specs) {
    return rules.stream()
        .flatMap(rule -> rule.check(specs, context).stream())
        .sorted(LintFinding.ORDER)
        .toList();
  }
}
