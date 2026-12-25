package io.github.testotter.core.lint;

import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ExampleTable;
import java.util.regex.Pattern;

/** TOL009: an example-table header that is not a valid identifier. */
final class Tol009TableHeaderNames extends SpecRule {

  private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

  Tol009TableHeaderNames() {
    super("TOL009", Severity.ERROR);
  }

  @Override
  void check(final ParsedSpec spec, final LintContext context, final Reporter report) {
    for (final Clause clause : spec.clauses()) {
      clause.table().ifPresent(table -> checkHeader(table, report));
    }
  }

  private static void checkHeader(final ExampleTable table, final Reporter report) {
    for (final String name : table.header()) {
      if (!IDENTIFIER.matcher(name).matches()) {
        report.at(
            table.firstLine(),
            "table header '" + name + "' is not a valid identifier (letters, digits, _)");
      }
    }
  }
}
