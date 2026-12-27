package io.github.testotter.gradle;

import io.github.testotter.core.verify.ConsoleReport;
import io.github.testotter.core.verify.FixCommands;
import io.github.testotter.core.verify.Outcome;
import io.github.testotter.engine.VerifyOptions;
import io.github.testotter.engine.VerifyResult;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;

/**
 * {@code testotterVerify} (LLD §12, §16.4): checks that the managed tests match the specifications;
 * a failing verdict fails the task. The engine writes {@code build/testotter/verify/verify.json}.
 */
@CacheableTask
public abstract class TestotterVerifyTask extends TestotterDatedTask {

  /** Creates the task; Gradle instantiates it. */
  public TestotterVerifyTask() {
    // Properties are set by the plugin.
  }

  /**
   * {@code build/testotter/verify/verify.json}.
   *
   * @return the report
   */
  @OutputFile
  public abstract RegularFileProperty getReport();

  /** Verifies the project. */
  @TaskAction
  public void verify() {
    final VerifyResult result = run(engine -> engine.verify(new VerifyOptions()));
    final String text = text(result);
    if (result.failed()) {
      throw new TestotterVerificationException(text);
    }
    if (result.report().counts(Outcome.WARN).isEmpty()) {
      getLogger().info(text);
    } else {
      getLogger().warn(text);
    }
  }

  /** The console report (LLD §12.4) and the specs that cannot be parsed. */
  static String text(final VerifyResult result) {
    final StringBuilder text =
        new StringBuilder(new ConsoleReport(FixCommands.GRADLE).format(result.report()));
    result
        .invalidSpecs()
        .forEach(spec ->
            text.append("  invalid specification ")
                .append(spec)
                .append("; ./gradlew testotterLint shows the errors\n"));
    return text.substring(0, text.length() - 1);
  }
}
