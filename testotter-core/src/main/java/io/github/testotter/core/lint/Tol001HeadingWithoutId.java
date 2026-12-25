package io.github.testotter.core.lint;

import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.core.spec.UnidentifiedHeading;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** TOL001: a level-2 heading without clause ID; the fix assigns the next free ID (LLD §6). */
final class Tol001HeadingWithoutId implements LintRule {

  @Override
  public String id() {
    return "TOL001";
  }

  @Override
  public Severity severity() {
    return Severity.ERROR;
  }

  @Override
  public List<LintFinding> check(final SpecSet specs, final LintContext context) {
    final IdAssigner ids = new IdAssigner(specs, context.locks());
    final List<LintFinding> findings = new ArrayList<>();
    for (final ParsedSpec spec : specs.specs()) {
      final Map<UnidentifiedHeading, Optional<Fix>> fixes = ids.fixes(spec);
      for (final UnidentifiedHeading heading : spec.unidentifiedHeadings()) {
        findings.add(
            new LintFinding(
                id(),
                severity(),
                spec.path(),
                heading.line(),
                "level-2 heading without clause ID: '"
                    + heading.text()
                    + "' (expected '## PREFIX-NNN Title')",
                fixes.get(heading)));
      }
    }
    return findings;
  }
}
