package io.github.testotter.engine;

import io.github.testotter.core.lint.LintContext;
import io.github.testotter.core.lint.LintFinding;
import io.github.testotter.core.lint.LintFixer;
import io.github.testotter.core.lint.LintReport;
import io.github.testotter.core.lint.Linter;
import io.github.testotter.core.lint.SpecSet;
import io.github.testotter.core.lint.TestClassLookup;
import io.github.testotter.core.lint.TestMethodLookup;
import io.github.testotter.core.lock.LockFileLookup;
import io.github.testotter.core.lock.LockStore;
import io.github.testotter.core.project.ProjectSnapshot;
import io.github.testotter.spi.report.ReportKind;
import java.io.IOException;
import java.util.List;

/** {@link TestotterEngine#lint} (LLD §6). */
final class LintOperation {

  private LintOperation() {}

  static LintResult run(final EngineContext context, final LintOptions options) {
    context.check("lint");
    final Linter linter =
        new Linter(
            new LintContext(
                context.adapter().symbols(context.layout()),
                new LockFileLookup(new LockStore(context.projectDir())),
                ProjectSnapshot.loadSteering(context.projectDir(), context.steeringSources()),
                TestClassLookup.planned(context.adapter(), context.filePlans()),
                TestMethodLookup.of(context.adapter())));
    SpecSet specs = specs(context);
    List<LintFinding> findings = linter.lint(specs);
    final List<String> fixed = options.fix() ? fix(specs, findings) : List.of();
    if (!fixed.isEmpty()) {
      specs = specs(context);
      findings = linter.lint(specs);
    }
    final String json = LintReport.toJson(findings);
    context.publish(ReportKind.LINT, json);
    return new LintResult(findings, fixed, json);
  }

  private static SpecSet specs(final EngineContext context) {
    return new SpecSet(ProjectSnapshot.parseSpecs(context.projectDir(), context.config().specs()));
  }

  private static List<String> fix(final SpecSet specs, final List<LintFinding> findings) {
    try {
      return LintFixer.fix(specs, findings);
    } catch (IOException e) {
      throw EngineErrors.ioFailed("cannot write the fixed specs: " + e.getMessage(), e);
    }
  }
}
