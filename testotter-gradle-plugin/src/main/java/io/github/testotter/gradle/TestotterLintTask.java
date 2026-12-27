package io.github.testotter.gradle;

import io.github.testotter.core.lint.LintFinding;
import io.github.testotter.core.lint.Severity;
import io.github.testotter.engine.LintOptions;
import io.github.testotter.engine.LintResult;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.Classpath;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;

/**
 * {@code testotterLint} (LLD §6, §16.4): lints the specifications; an error fails the task. The
 * engine writes {@code build/testotter/lint/lint.json}.
 */
@CacheableTask
public abstract class TestotterLintTask extends TestotterEngineTask {

  /** Creates the task; Gradle instantiates it. */
  public TestotterLintTask() {
    // Properties are set by the plugin.
  }

  /**
   * The compile class path of {@code main}, where subjects that are not main sources are looked up
   * (TOL005).
   *
   * @return the class path
   */
  @Classpath
  public abstract ConfigurableFileCollection getCompileClasspath();

  /**
   * {@code build/testotter/lint/lint.json}.
   *
   * @return the report
   */
  @OutputFile
  public abstract RegularFileProperty getReport();

  @Override
  List<Path> compileClasspath() {
    return files(getCompileClasspath());
  }

  /** Lints the specifications. */
  @TaskAction
  public void lint() {
    final LintResult result = run(engine -> engine.lint(new LintOptions(false)));
    final String text = text(result);
    if (result.failed()) {
      throw new TestotterVerificationException(text);
    }
    if (result.findings().isEmpty()) {
      getLogger().info(text);
    } else {
      getLogger().warn(text);
    }
  }

  /** One line per finding, then the summary, like {@code testotter lint}. */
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
    final long errors = count(result, Severity.ERROR);
    final long warnings = count(result, Severity.WARN);
    out.append("Testotter lint: ");
    if (errors + warnings == 0) {
      out.append("no findings");
    } else {
      out.append(errors).append(" error(s), ").append(warnings).append(" warning(s)");
    }
    return out.toString();
  }

  private static long count(final LintResult result, final Severity severity) {
    return result.findings().stream().filter(f -> f.severity() == severity).count();
  }
}
