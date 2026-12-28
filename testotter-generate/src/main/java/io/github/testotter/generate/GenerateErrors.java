package io.github.testotter.generate;

import io.github.testotter.model.TestotterException;
import java.io.IOException;
import java.io.UncheckedIOException;

/** The errors of the generation pipeline ({@code TOE-901}–{@code TOE-919}, LLD §17). */
public final class GenerateErrors {

  private GenerateErrors() {}

  /**
   * An invalid generation request or setting, such as an unknown {@code --spec} or {@code --clause}
   * entry.
   *
   * @param message what is wrong
   * @return the exception, {@code TOE-901}
   */
  public static TestotterException invalidRequest(final String message) {
    return invalidRequest(message, null);
  }

  /**
   * An invalid generation setting, with the error that rejected it.
   *
   * @param message what is wrong
   * @param cause the error, or {@code null}
   * @return the exception, {@code TOE-901}
   */
  public static TestotterException invalidRequest(final String message, final Throwable cause) {
    return new TestotterException(
        "TOE-901",
        message,
        "check --spec (spec paths relative to the project, with /), --clause and the generate"
            + " settings in testotter.yaml",
        cause);
  }

  /**
   * A file of the generation context cannot be read, such as the managed test class.
   *
   * @param file the file, relative to the project
   * @param cause the I/O error
   * @return the exception, {@code TOE-902}
   */
  public static TestotterException unreadable(final String file, final IOException cause) {
    return new TestotterException(
        "TOE-902",
        "cannot read " + file + " for the generation context: " + cause.getMessage(),
        "check that the file exists and can be read",
        cause);
  }

  /**
   * A prompt template the renderer cannot use: no {@code <!-- testotter:user -->} marker, or an
   * unknown placeholder.
   *
   * @param templateId the template ID
   * @param problem what is wrong
   * @return the exception, {@code TOE-903}
   */
  public static TestotterException invalidTemplate(final String templateId, final String problem) {
    return new TestotterException(
        "TOE-903",
        "prompt template " + templateId + " cannot be rendered: " + problem,
        "the language adapter ships a broken template; report it to its maintainers (LLD §10.3)");
  }

  /**
   * No agent adapter can run the generation: none is configured, or the configured one is not on
   * the generation class path (LLD §10.5).
   *
   * @param message what is missing
   * @return the exception, code {@code TOE-904}
   */
  public static TestotterException noAgent(final String message) {
    return new TestotterException(
        "TOE-904",
        message,
        "set agent.generate.adapter (and its settings) in testotter.yaml to an adapter on the"
            + " generation class path, such as anthropic, bedrock, claude-code or scripted");
  }

  /**
   * A file of the generation run cannot be written or deleted: a managed test class, a lock file, a
   * report or the agent's work directory.
   *
   * @param file the file, relative to the project with {@code /} where possible
   * @param cause the I/O error
   * @return the exception, code {@code TOE-908}
   */
  public static TestotterException unwritable(final String file, final IOException cause) {
    return unwritable(file, cause.getMessage(), cause);
  }

  /**
   * A file of the generation run cannot be written, as reported by shared code.
   *
   * @param file the file, relative to the project with {@code /} where possible
   * @param cause the wrapped I/O error
   * @return the exception, code {@code TOE-908}
   */
  public static TestotterException unwritable(final String file, final UncheckedIOException cause) {
    return unwritable(file, cause.getCause().getMessage(), cause);
  }

  private static TestotterException unwritable(
      final String file, final String problem, final Exception cause) {
    return new TestotterException(
        "TOE-908",
        "cannot write " + file + ": " + problem,
        "check that the project and its build directory can be written",
        cause);
  }
}
