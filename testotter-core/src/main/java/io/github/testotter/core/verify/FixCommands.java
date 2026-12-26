package io.github.testotter.core.verify;

import java.util.Objects;

/**
 * The commands that fix hints name, so each front end prints its own (Gradle task or CLI).
 *
 * @param generate regenerates tests, e.g. {@code ./gradlew testotterGenerate}
 * @param lock migrates renames and relocks, e.g. {@code ./gradlew testotterLock}
 * @param adopt adopts a hand-written test, e.g. {@code ./gradlew testotterAdopt}
 * @param baseline recreates the baseline, e.g. {@code ./gradlew testotterBaseline}
 */
public record FixCommands(String generate, String lock, String adopt, String baseline) {

  /** The Gradle plugin's tasks (LLD §16). */
  public static final FixCommands GRADLE =
      new FixCommands(
          "./gradlew testotterGenerate",
          "./gradlew testotterLock",
          "./gradlew testotterAdopt",
          "./gradlew testotterBaseline");

  /** Rejects missing components. */
  public FixCommands {
    Objects.requireNonNull(generate, "generate");
    Objects.requireNonNull(lock, "lock");
    Objects.requireNonNull(adopt, "adopt");
    Objects.requireNonNull(baseline, "baseline");
  }
}
