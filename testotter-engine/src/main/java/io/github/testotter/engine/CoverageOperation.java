package io.github.testotter.engine;

import io.github.testotter.core.coverage.CoverageEngine;
import io.github.testotter.core.coverage.CoverageInput;
import io.github.testotter.core.coverage.CoverageJson;
import io.github.testotter.core.coverage.CoverageReport;
import io.github.testotter.core.coverage.CoverageThresholds;
import io.github.testotter.core.coverage.TestResultReader;
import io.github.testotter.core.coverage.TestResults;
import io.github.testotter.core.project.ProjectSnapshot;
import io.github.testotter.core.verify.CurrentSpec;
import io.github.testotter.engine.config.TestotterConfig;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.report.ReportKind;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * {@link TestotterEngine#coverage} (LLD §13): verifies the project again, so the clause states
 * cannot be stale, and reads the test reports.
 */
final class CoverageOperation {

  private CoverageOperation() {}

  static CoverageResult run(final EngineContext context, final CoverageOptions options) {
    context.check("coverage");
    final ProjectSnapshot snapshot = context.snapshot();
    final List<Path> directories =
        options.resultDirectories().stream().map(context.projectDir()::resolve).toList();
    final TestResults results = TestResultReader.read(directories);
    results
        .missingDirectories()
        .forEach(dir ->
            context.env().warnings().accept("no test reports in " + EngineContext.slashes(dir)));
    // Strong tests need the guardrails G006 and G009 (T9.4); until then no clause reaches L3.
    final CoverageReport report =
        CoverageEngine.compute(
            new CoverageInput(
                snapshot.specs().stream().map(CurrentSpec::spec).toList(),
                context.verify(snapshot),
                results,
                Set.of(),
                snapshot.locks(),
                testFiles(context.projectDir(), snapshot)));
    final String json = CoverageJson.toJson(report);
    context.publish(ReportKind.COVERAGE, json);
    final TestotterConfig.Coverage thresholds = context.config().coverage();
    return new CoverageResult(
        report,
        new CoverageThresholds(thresholds.minPassing(), thresholds.minStrong()).breaches(report),
        json);
  }

  private static Map<String, String> testFiles(
      final Path projectDir, final ProjectSnapshot snapshot) {
    final Map<String, String> files = new TreeMap<>();
    for (final DiscoveredTest test : snapshot.discovery().tests()) {
      files.put(test.id(), EngineContext.slashes(projectDir.relativize(test.file())));
    }
    return files;
  }
}
