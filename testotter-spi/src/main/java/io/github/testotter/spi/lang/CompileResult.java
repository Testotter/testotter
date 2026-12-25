package io.github.testotter.spi.lang;

import java.util.List;

/**
 * Result of compiling generated files (LLD §9.5).
 *
 * @param errors the compile errors; empty on success
 */
public record CompileResult(List<CompileError> errors) {

  /** Copies the errors. */
  public CompileResult {
    errors = List.copyOf(errors);
  }

  /**
   * Tells whether compilation succeeded.
   *
   * @return {@code true} if there are no errors
   */
  public boolean success() {
    return errors.isEmpty();
  }
}
