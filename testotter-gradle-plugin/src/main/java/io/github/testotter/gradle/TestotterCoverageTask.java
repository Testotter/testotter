package io.github.testotter.gradle;

import io.github.testotter.core.coverage.CoverageLevel;
import io.github.testotter.core.coverage.CoverageReport;
import io.github.testotter.core.coverage.ThresholdBreach;
import io.github.testotter.engine.CoverageOptions;
import io.github.testotter.engine.CoverageResult;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.tasks.IgnoreEmptyDirectories;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

/**
 * {@code testotterCoverage} (LLD §13, §16.4): verifies again, reads the Open Test Reporting files
 * of the managed test tasks and fails below a threshold. The engine writes {@code
 * build/testotter/coverage/} ({@code coverage.json}, {@code cobertura.xml}, {@code html/}).
 */
@DisableCachingByDefault(because = "the test reports change with every test run")
public abstract class TestotterCoverageTask extends TestotterDatedTask {

  /** Creates the task; Gradle instantiates it. */
  public TestotterCoverageTask() {
    // Properties are set by the plugin.
  }

  /**
   * The report directory of {@code testotterTest}; always read, so a missing directory is a
   * warning.
   *
   * @return the directory
   */
  @InputFiles
  @PathSensitive(PathSensitivity.RELATIVE)
  @IgnoreEmptyDirectories
  public abstract DirectoryProperty getUnitResults();

  /**
   * The report directories of {@code testotterIntegrationTest} and {@code testotterPendingTest};
   * read when they exist, since those tasks are not part of every build.
   *
   * @return the directories
   */
  @InputFiles
  @PathSensitive(PathSensitivity.RELATIVE)
  @IgnoreEmptyDirectories
  public abstract ConfigurableFileCollection getOtherResults();

  /**
   * {@code build/testotter/coverage}.
   *
   * @return the directory
   */
  @OutputDirectory
  public abstract DirectoryProperty getReportDir();

  /** Computes the coverage of the clauses. */
  @TaskAction
  public void coverage() {
    final CoverageResult result = run(engine -> engine.coverage(new CoverageOptions(results())));
    final String text = text(result);
    if (result.failed()) {
      throw new TestotterVerificationException(text);
    }
    getLogger().lifecycle(text);
  }

  private List<Path> results() {
    final List<Path> dirs = new ArrayList<>();
    dirs.add(getUnitResults().get().getAsFile().toPath());
    getOtherResults().getFiles().stream()
        .filter(File::isDirectory)
        .map(File::toPath)
        .forEach(dirs::add);
    return dirs;
  }

  /** The level counts and ratios, then one line per breached threshold, like the CLI. */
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
        .append(ratio(report.strongRatio()));
    for (final ThresholdBreach breach : result.breaches()) {
      out.append("\n  below threshold ")
          .append(breach.threshold())
          .append(": ")
          .append(ratio(breach.ratio()))
          .append(" < ")
          .append(ratio(breach.minimum()));
    }
    return out.toString();
  }

  private static String ratio(final double value) {
    return String.format(Locale.ROOT, "%.2f", value);
  }
}
