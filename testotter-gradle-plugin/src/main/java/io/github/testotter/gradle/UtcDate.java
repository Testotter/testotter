package io.github.testotter.gradle;

import java.time.Clock;
import java.time.LocalDate;
import org.gradle.api.provider.ValueSource;
import org.gradle.api.provider.ValueSourceParameters;

/**
 * Today's UTC date as an ISO string. A value source, so that the configuration cache entry, and
 * with it the {@code evaluationDate} input of {@code testotterVerify}, follows the date.
 */
public abstract class UtcDate implements ValueSource<String, ValueSourceParameters.None> {

  /** Creates the source; Gradle instantiates it. */
  public UtcDate() {
    // No parameters.
  }

  @Override
  public String obtain() {
    return LocalDate.now(Clock.systemUTC()).toString();
  }
}
