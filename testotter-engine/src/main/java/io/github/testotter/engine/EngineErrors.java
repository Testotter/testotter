package io.github.testotter.engine;

import io.github.testotter.model.TestotterException;

/** The engine operation errors (LLD §17, §25). */
final class EngineErrors {

  /** No running language adapter has the configured ID. */
  static final String NO_LANGUAGE = "TOE-701";

  /** An operation names a spec or clause that does not exist. */
  static final String UNKNOWN_TARGET = "TOE-702";

  /** A project file cannot be read or written. */
  static final String IO = "TOE-703";

  private EngineErrors() {}

  static TestotterException noLanguage(final String language) {
    return new TestotterException(
        NO_LANGUAGE,
        "no language adapter " + language + " is on the extension class path",
        "set `language` in testotter.yaml to an installed adapter, or add the adapter");
  }

  static TestotterException unknownTarget(final String message) {
    return new TestotterException(
        UNKNOWN_TARGET,
        message,
        "check the spec path (relative to the project, with /) and clause ID");
  }

  static TestotterException io(final String message, final Throwable cause) {
    return new TestotterException(
        IO, message, "check that the project files can be read and written", cause);
  }
}
