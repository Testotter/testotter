package io.github.testotter.engine;

import java.nio.file.Path;
import java.util.List;

/**
 * Options of {@link TestotterEngine#coverage}.
 *
 * @param resultDirectories the test report directories (LLD §13), relative to the project or
 *     absolute
 */
public record CoverageOptions(List<Path> resultDirectories) {

  /** Copies the list. */
  public CoverageOptions {
    resultDirectories = List.copyOf(resultDirectories);
  }
}
