package io.github.testotter.gradle;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;

/**
 * Paths compared with the project directory. Gradle resolves files to their canonical form, so a
 * project reached through a symbolic link ({@code /var} → {@code /private/var} on macOS) or a
 * Windows short name ({@code RUNNER~1}) is compared in that form too.
 */
final class ProjectPaths {

  private ProjectPaths() {}

  /** The absolute path with links, short names, {@code .} and {@code ..} resolved. */
  static Path canonical(final Path path) {
    try {
      return path.toFile().getCanonicalFile().toPath();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot resolve " + path, e);
    }
  }
}
