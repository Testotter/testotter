package io.github.testotter.gradle;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import org.gradle.api.InvalidUserDataException;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.Optional;
import org.gradle.work.DisableCachingByDefault;

/**
 * A task whose result depends on the evaluation date of pending clauses (LLD §5.5, §16.4): {@code
 * testotterVerify} and {@code testotterCoverage}, which verifies again.
 */
@DisableCachingByDefault(because = "Abstract base class: each dated task declares its own caching")
public abstract class TestotterDatedTask extends TestotterEngineTask {

  /** The Gradle property that sets the evaluation date (LLD §5.5). */
  public static final String EVALUATION_DATE_PROPERTY = "testotter.evaluationDate";

  /** Creates the task; Gradle instantiates it. */
  public TestotterDatedTask() {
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

  @Override
  Clock clock() {
    return on(day(getEvaluationDay().get()), Clock.systemUTC());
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
