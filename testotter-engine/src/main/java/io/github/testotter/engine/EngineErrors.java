package io.github.testotter.engine;

import io.github.testotter.model.TestotterException;

/** The engine operation errors (LLD §17, §25). */
final class EngineErrors {

  /** No running language adapter has the configured ID. */
  static final String NO_LANGUAGE = "TOE-701";

  /** An operation names a spec or clause that does not exist. */
  static final String UNKNOWN_TARGET = "TOE-702";

  /** A project file cannot be read or written. */
  static final String IO_FAILED = "TOE-703";

  /** The engine has no generation service. */
  static final String NO_GENERATION = "TOE-905";

  /** Two specs plan the same managed test class. */
  static final String SHARED_TEST_CLASS = "TOE-906";

  /** Two clauses of a spec give the same test method name (T10.10, lint TOL016). */
  static final String SHARED_TEST_METHOD = "TOE-909";

  private EngineErrors() {}

  static TestotterException noGeneration() {
    return new TestotterException(
        NO_GENERATION,
        "generation is not available: the engine environment has no generation service",
        "run generate from a front end that loads the generation class path (testotter generate,"
            + " the testotterGenerate task), or pass a GenerationService with"
            + " EngineEnvironment.withGenerationService");
  }

  static TestotterException sharedTestClass(
      final String testClass, final String first, final String second) {
    return new TestotterException(
        SHARED_TEST_CLASS,
        "specs %s and %s both generate the test class %s".formatted(first, second, testClass),
        "give one of the specs another testClass in its front matter");
  }

  static TestotterException sharedTestMethod(
      final String spec, final String first, final String second, final String method) {
    return new TestotterException(
        SHARED_TEST_METHOD,
        "clauses %s and %s of %s both give the test method name %s"
            .formatted(first, second, spec, method),
        "give the clauses different titles; testotter lint reports this as TOL016");
  }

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

  static TestotterException ioFailed(final String message, final Throwable cause) {
    return new TestotterException(
        IO_FAILED, message, "check that the project files can be read and written", cause);
  }
}
