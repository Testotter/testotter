package io.github.testotter.cli;

import io.github.testotter.core.lint.LintFinding;
import io.github.testotter.core.lint.Severity;
import io.github.testotter.engine.LintOptions;
import io.github.testotter.engine.LintResult;
import io.github.testotter.engine.TestotterEngine;
import java.util.Locale;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/** {@code testotter lint [--fix]}. */
@Command(name = "lint", description = "Checks the specifications against the lint rules.")
final class LintCommand extends EngineCommand {

  @Option(names = "--fix", description = "Applies the safe fixes to the specification files.")
  private boolean fix;

  @Override
  CommandOutput run(final TestotterEngine engine, final CliPaths paths) {
    final LintResult result = engine.lint(new LintOptions(fix));
    return new CommandOutput(text(result), result.json(), result.failed());
  }

  /** One line per finding and fixed file, then the summary. */
  static String text(final LintResult result) {
    final StringBuilder out = new StringBuilder(256);
    for (final LintFinding finding : result.findings()) {
      out.append(finding.path())
          .append(':')
          .append(finding.line())
          .append(": ")
          .append(finding.severity().name().toLowerCase(Locale.ROOT))
          .append(' ')
          .append(finding.ruleId())
          .append(' ')
          .append(finding.message())
          .append('\n');
    }
    result.fixedSpecs().forEach(spec -> out.append("fixed ").append(spec).append('\n'));
    final long errors = count(result, Severity.ERROR);
    final long warnings = count(result, Severity.WARN);
    out.append("Testotter lint: ");
    if (errors + warnings == 0) {
      out.append("no findings");
    } else {
      out.append(errors).append(" error(s), ").append(warnings).append(" warning(s)");
    }
    return out.append('\n').toString();
  }

  private static long count(final LintResult result, final Severity severity) {
    return result.findings().stream().filter(f -> f.severity() == severity).count();
  }
}
