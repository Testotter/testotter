package io.github.testotter.core.pipeline;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/** Copies and edits the fixture projects under {@code projects/}; the resources stay unchanged. */
final class FixtureProject {

  private FixtureProject() {}

  /** Copies {@code projects/<name>} to {@code target}. */
  static Path copy(final String name, final Path target) throws IOException {
    final Path source;
    try {
      source = Path.of(FixtureProject.class.getResource("/projects/" + name).toURI());
    } catch (URISyntaxException e) {
      throw new IllegalStateException(e);
    }
    try (Stream<Path> files = Files.walk(source)) {
      for (final Path file : files.toList()) {
        final Path copy = target.resolve(source.relativize(file).toString().replace('\\', '/'));
        if (Files.isDirectory(file)) {
          Files.createDirectories(copy);
        } else {
          Files.copy(file, copy);
        }
      }
    }
    return target;
  }

  /** Replaces the only occurrence of {@code target} in a project file. */
  static void replace(
      final Path dir, final String file, final String target, final String replacement)
      throws IOException {
    final Path path = dir.resolve(file);
    final String text = Files.readString(path, StandardCharsets.UTF_8);
    final int at = text.indexOf(target);
    if (at < 0 || text.indexOf(target, at + 1) >= 0) {
      throw new IllegalArgumentException(file + " must contain " + target + " exactly once");
    }
    Files.writeString(
        path,
        text.substring(0, at) + replacement + text.substring(at + target.length()),
        StandardCharsets.UTF_8);
  }

  /** Writes a project file, creating its directories. */
  static void write(final Path dir, final String file, final String text) throws IOException {
    final Path path = dir.resolve(file);
    Files.createDirectories(path.getParent());
    Files.writeString(path, text, StandardCharsets.UTF_8);
  }
}
