package io.github.testotter.lang.java;

import io.github.testotter.model.TestotterException;
import java.nio.file.Path;
import java.util.List;

/** Error codes of the Java adapter (LLD §17). */
final class JavaErrors {

  /** The subject class of a unit spec is missing or not found in the main sources. */
  static final String SUBJECT_NOT_FOUND = "TOE-301";

  /** No managed test class can be named for a spec. */
  static final String NO_TEST_CLASS = "TOE-303";

  /** A Java source file cannot be read or parsed. */
  static final String UNPARSEABLE_SOURCE = "TOE-302";

  /** The running Java has no system compiler (a JRE, not a JDK). */
  static final String NO_COMPILER = "TOE-920";

  /** The JUnit Platform cannot run on the test runtime class path. */
  static final String NO_PLATFORM = "TOE-921";

  /** The class output directory cannot be cleaned or written. */
  static final String OUTPUT_FAILED = "TOE-922";

  /** google-java-format cannot run in this JVM: the {@code jdk.compiler} exports are missing. */
  static final String FORMATTER_BLOCKED = "TOE-907";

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
        "set 'driver', 'probes' and 'fixtures' to names of @TestotterDriver, @TestotterProbe and"
            + " @TestotterFixtures classes in the support sources (lint TOL006)");
  }

  static TestotterException noTestClass(final String message) {
    return new TestotterException(
        NO_TEST_CLASS,
        message,
        "set 'testClass' in the spec's front matter, or generate.integrationPackage in"
            + " testotter.yaml to a package and the spec directories and file name to valid Java"
            + " names (lint TOL015)");
  }

  static TestotterException unparseableSource(
      final String file, final String problem, final Throwable cause) {
    return new TestotterException(
        UNPARSEABLE_SOURCE,
        "cannot parse " + file + ": " + problem,
        "fix the Java source so that it compiles",
        cause);
  }

  static TestotterException noCompiler() {
    return new TestotterException(
        NO_COMPILER,
        "the running Java has no system compiler (javax.tools)",
        "run Gradle or the testotter CLI on a JDK 21+, not a JRE");
  }

  static TestotterException noPlatform(final String problem, final Throwable cause) {
    return new TestotterException(
        NO_PLATFORM,
        "the JUnit Platform cannot run the generated tests: " + problem,
        "put org.junit.platform:junit-platform-launcher and a JUnit engine of the same JUnit"
            + " release on the test runtime class path",
        cause);
  }

  static TestotterException outputFailed(final Path dir, final Throwable cause) {
    return new TestotterException(
        OUTPUT_FAILED,
        "cannot clean or write the class output directory " + dir.toString().replace('\\', '/'),
        "check that the directory is writable and no other process holds files in it",
        cause);
  }

  static TestotterException formatterBlocked(final List<String> flags, final Throwable cause) {
    return new TestotterException(
        FORMATTER_BLOCKED,
        "google-java-format cannot access the Java compiler; the JVM needs "
            + String.join(" ", flags),
        "start the JVM with these flags: the testotter start script sets them (add them to"
            + " JAVA_OPTS if you start the CLI another way), a Gradle worker or test task takes"
            + " them as jvmArgs, an embedding application on its java command line",
        cause);
  }
}
