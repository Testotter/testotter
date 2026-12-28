package io.github.testotter.generate;

import io.github.testotter.model.TestotterException;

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
    return new TestotterException(
        "TOE-901",
        message,
        "check --spec (spec paths relative to the project, with /), --clause and the generate"
            + " settings in testotter.yaml");
  }
}
