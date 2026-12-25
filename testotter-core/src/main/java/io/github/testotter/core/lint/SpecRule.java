package io.github.testotter.core.lint;

import io.github.testotter.core.spec.ParsedSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** A rule that looks at one spec at a time. */
abstract class SpecRule implements LintRule {

  private final String id;
  private final Severity severity;

  SpecRule(final String id, final Severity severity) {
    this.id = id;
    this.severity = severity;
  }

  @Override
  public final String id() {
    return id;
  }

  @Override
  public final Severity severity() {
    return severity;
  }

  @Override
  public final List<LintFinding> check(final SpecSet specs, final LintContext context) {
    final List<LintFinding> findings = new ArrayList<>();
    for (final ParsedSpec spec : specs.specs()) {
      check(spec, context, new Reporter(spec, findings));
    }
    return findings;
  }

  /** Checks one spec and reports its findings. */
  abstract void check(ParsedSpec spec, LintContext context, Reporter report);

  /** Adds findings of this rule for one spec. */
  final class Reporter {

    private final ParsedSpec spec;
    private final List<LintFinding> findings;

    private Reporter(final ParsedSpec spec, final List<LintFinding> findings) {
      this.spec = spec;
      this.findings = findings;
    }

    void at(final int line, final String message) {
      at(line, message, Optional.empty());
    }

    void at(final int line, final String message, final Optional<Fix> fix) {
      findings.add(new LintFinding(id, severity, spec.path(), line, message, fix));
    }
  }
}
