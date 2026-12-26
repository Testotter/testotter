package io.github.testotter.lang.java;

import io.github.testotter.model.Level;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.ProjectLayout;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Specs and layouts over the {@code subject/main} fixture sources. */
final class JavaFixture {

  private JavaFixture() {}

  static Path fixtureMain() {
    return resource("/subject/main");
  }

  /** Returns a test resource directory as a path. */
  static Path resource(final String name) {
    try {
      return Path.of(JavaFixture.class.getResource(name).toURI());
    } catch (URISyntaxException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Copies the fixture sources to {@code dir/src/main/java}. */
  static Path copyMain(final Path dir) throws IOException {
    final Path source = fixtureMain();
    final Path target = dir.resolve("src/main/java");
    try (Stream<Path> files = Files.walk(source)) {
      for (final Path file : files.toList()) {
        final Path copy = target.resolve(source.relativize(file).toString());
        if (Files.isDirectory(file)) {
          Files.createDirectories(copy);
        } else {
          Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
        }
      }
    }
    return target;
  }

  static ProjectLayout layout(final List<Path> mainSources, final List<Path> classpath) {
    return new ProjectLayout(
        Path.of("."), mainSources, List.of(), List.of(), List.of(), classpath, List.of());
  }

  static ProjectLayout testLayout(final List<Path> managed, final List<Path> handWritten) {
    return new ProjectLayout(
        Path.of("."), List.of(), List.of(), managed, handWritten, List.of(), List.of());
  }

  static ProjectLayout layout(final Path main) {
    return layout(List.of(main), List.of());
  }

  static Spec spec(final Level level, final Optional<String> subject, final boolean contextBodies) {
    return new Spec(
        Path.of("specs/refund.md"),
        1,
        level,
        subject,
        Optional.empty(),
        List.of(),
        List.of(),
        List.of(),
        Optional.empty(),
        Optional.empty(),
        Optional.empty(),
        contextBodies,
        Optional.empty(),
        List.of());
  }

  static Spec unit(final String subject) {
    return spec(Level.UNIT, Optional.of(subject), false);
  }
}
