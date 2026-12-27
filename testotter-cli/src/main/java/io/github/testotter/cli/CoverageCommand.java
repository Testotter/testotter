package io.github.testotter.cli;

import io.github.testotter.core.coverage.CoverageLevel;
import io.github.testotter.core.coverage.CoverageReport;
import io.github.testotter.core.coverage.ThresholdBreach;
import io.github.testotter.engine.CoverageOptions;
import io.github.testotter.engine.CoverageResult;
import io.github.testotter.engine.TestotterEngine;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/** {@code testotter coverage --results <dir>…}. */
@Command(name = "coverage", description = "Reports how well the tests cover the clauses.")
final class CoverageCommand extends EngineCommand {

  @Option(
      names = "--results",
      arity = "1..*",
      required = true,
      paramLabel = "<dir>",
      description = "A directory of test results (Open Test Reporting XML); repeatable.")
  private List<Path> results = new ArrayList<>();

  @Override
  CommandOutput run(final TestotterEngine engine, final CliPaths paths) {
    final CoverageResult result =
        engine.coverage(
            new CoverageOptions(
                results.stream().map(dir -> paths.directory("--results", dir)).toList()));
    return new CommandOutput(text(result), result.json(), result.failed());
  }

  /** The level counts and ratios, then one line per breached threshold. */
  static String text(final CoverageResult result) {
    final CoverageReport report = result.report();
    final StringBuilder out =
        new StringBuilder(128)
            .append("Testotter coverage: ")
            .append(report.clauses().size())
            .append(" clause(s)");
    for (final CoverageLevel level : CoverageLevel.values()) {
      out.append(", ").append(level).append(' ').append(report.count(level));
    }
    out.append("\n  passing ")
        .append(ratio(report.passingRatio()))
        .append(", strong ")
        .append(ratio(report.strongRatio()))
        .append('\n');
    for (final ThresholdBreach breach : result.breaches()) {
      out.append("  below threshold ")
          .append(breach.threshold())
          .append(": ")
          .append(ratio(breach.ratio()))
          .append(" < ")
          .append(ratio(breach.minimum()))
          .append('\n');
    }
    return out.toString();
  }

  private static String ratio(final double value) {
    return String.format(Locale.ROOT, "%.2f", value);
  }
}
