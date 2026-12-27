package io.github.testotter.gradle;

import io.github.testotter.core.verify.ConsoleReport;
import io.github.testotter.core.verify.FixCommands;
import io.github.testotter.core.verify.Outcome;
import io.github.testotter.engine.VerifyOptions;
import io.github.testotter.engine.VerifyResult;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import org.gradle.api.InvalidUserDataException;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;

/**
 * {@code testotterVerify} (LLD §12, §16.4): checks that the managed tests match the specifications;
 * a failing verdict fails the task. The engine writes {@code build/testotter/verify/verify.json}.
 */
@CacheableTask
public abstract class TestotterVerifyTask extends TestotterEngineTask {

  /** The Gradle property that sets the evaluation date (LLD §5.5). */
  public static final String EVALUATION_DATE_PROPERTY = "testotter.evaluationDate";

  /** Creates the task; Gradle instantiates it. */
  public TestotterVerifyTask() {
    // Properties are set by the plugin.
  }

  /**
   * The UTC date the engine clock shows: {@code -Ptestotter.evaluationDate}, otherwise today.
   *
   * @return the ISO date
   */
  @Internal
  public abstract Property<String> getEvaluationDay();

  /**
   * The evaluation date of pending clauses, an input only when {@code verify.pending.enabled} is
   * true (LLD §16.4).
   *
   * @return the ISO date, or no value
   */
  @Input
  @Optional
  public abstract Property<String> getEvaluationDate();

  /**
   * {@code build/testotter/verify/verify.json}.
   *
   * @return the report
   */
  @OutputFile
  public abstract RegularFileProperty getReport();

  @Override
  Clock clock() {
    return on(day(getEvaluationDay().get()), Clock.systemUTC());
  }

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

  /** A clock that shows the given UTC date and runs from the current time of day. */
  static Clock on(final LocalDate day, final Clock system) {
    final long days = ChronoUnit.DAYS.between(LocalDate.now(system), day);
    return Clock.offset(system, Duration.ofDays(days));
  }

  static LocalDate day(final String value) {
    try {
      return LocalDate.parse(value);
    } catch (DateTimeParseException e) {
      throw new InvalidUserDataException(
          EVALUATION_DATE_PROPERTY + " must be an ISO date such as 2027-01-31, not " + value, e);
    }
  }
}
