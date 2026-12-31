package io.github.testotter.gradle;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import org.gradle.api.InvalidUserDataException;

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

  /**
   * A {@code --spec} option: the path resolved against the project directory, relative to it with
   * {@code /}.
   *
   * @throws InvalidUserDataException if the path is outside the project directory
   */
  static String spec(final Path projectDir, final String spec) {
    final Path dir = canonical(projectDir);
    final Path resolved = canonical(dir.resolve(spec));
    if (!resolved.startsWith(dir)) {
      throw new InvalidUserDataException("--spec " + spec + " is outside the project directory");
    }
    return dir.relativize(resolved).toString().replace('\\', '/');
  }
}
