package io.github.testotter.engine.config;

import io.github.testotter.model.TestotterException;
import java.util.List;

/** The configuration errors (LLD §17, §26). */
final class ConfigErrors {

  private ConfigErrors() {}

  /** Error {@code TOE-601}: the configuration file is invalid; one problem per line. */
  static TestotterException invalidFile(final String file, final List<String> problems) {
    return new TestotterException(
        "TOE-601",
        "invalid configuration " + file + ":\n" + String.join("\n", problems),
        "fix the listed keys; LLD §26.1 lists every key of format 1");
  }

  /** Error {@code TOE-602}: a front-end override is invalid. */
  static TestotterException invalidOverride(final String frontEnd, final List<String> problems) {
    return new TestotterException(
        "TOE-602",
        "invalid " + frontEnd + " configuration override:\n" + String.join("\n", problems),
        "fix the option; LLD §26.1 lists every key and its type");
  }

  /** Error {@code TOE-603}: the configuration file cannot be read. */
  static TestotterException unreadable(final String file, final Exception cause) {
    return new TestotterException(
        "TOE-603",
        "cannot read configuration " + file + ": " + cause.getMessage(),
        "check that the file exists and is readable",
        cause);
  }
}
