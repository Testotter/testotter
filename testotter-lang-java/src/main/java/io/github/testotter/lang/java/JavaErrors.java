package io.github.testotter.lang.java;

import io.github.testotter.model.TestotterException;

/** Error codes of the Java adapter (LLD §17). */
final class JavaErrors {

  /** The subject class of a unit spec is missing or not found in the main sources. */
  static final String SUBJECT_NOT_FOUND = "TOE-301";

  /** A Java source file cannot be read or parsed. */
  static final String UNPARSEABLE = "TOE-302";

  private JavaErrors() {}

  static TestotterException subjectNotFound(final String message) {
    return new TestotterException(
        SUBJECT_NOT_FOUND,
        message,
        "set 'subject' to the fully qualified name of a class in the main sources (lint TOL005)");
  }

  static TestotterException driverNotFound(final String message) {
    return new TestotterException(
        SUBJECT_NOT_FOUND,
        message,
        "set 'driver' and 'probes' to names of @TestotterDriver and @TestotterProbe classes in"
            + " the support sources (lint TOL006)");
  }

  static TestotterException unparseable(
      final String file, final String problem, final Throwable cause) {
    return new TestotterException(
        UNPARSEABLE,
        "cannot parse " + file + ": " + problem,
        "fix the Java source so that it compiles",
        cause);
  }
}
