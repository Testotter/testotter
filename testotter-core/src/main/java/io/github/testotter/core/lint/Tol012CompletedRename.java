package io.github.testotter.core.lint;

import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.core.spec.SpecSyntax;
import io.github.testotter.model.Clause;
import java.util.Optional;

/** TOL012: a {@code renamed-from} marker whose migration is complete (§12.5). */
final class Tol012CompletedRename extends SpecRule {

  Tol012CompletedRename() {
    super("TOL012", Severity.WARN);
  }

  @Override
  void check(final ParsedSpec spec, final LintContext context, final Reporter report) {
    for (final Clause clause : spec.clauses()) {
      clause
          .renamedFrom()
          .filter(old -> context.locks().previousIds(spec.path(), clause.id()).contains(old))
          .ifPresent(old -> {
            final int line = SpecFacts.markerLine(spec, clause, Tol007UnknownRenameSource.MARKER);
            report.at(
                line,
                "rename from " + old + " is complete; remove the renamed-from marker",
                Optional.of(removeMarker(spec, line)));
          });
    }
  }

  /** Removes the renamed-from marker; deletes the line if nothing else is on it. */
  private static Fix removeMarker(final ParsedSpec spec, final int line) {
    final String text = spec.file().text().split("\\R", -1)[line - 1];
    final String rest =
        SpecSyntax.MARKER
            .matcher(text)
            .replaceAll(m ->
                Tol007UnknownRenameSource.MARKER.equals(m.group(1))
                    ? ""
                    : java.util.regex.Matcher.quoteReplacement(m.group()))
            .stripTrailing();
    return new Fix(line, rest.isBlank() ? Optional.empty() : Optional.of(rest));
  }
}
