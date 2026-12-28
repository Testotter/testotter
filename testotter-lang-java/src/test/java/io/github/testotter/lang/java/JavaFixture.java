package io.github.testotter.lang.java;

import io.github.testotter.spi.lang.ProjectLayout;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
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
    return copy(fixtureMain(), dir.resolve("src/main/java"));
  }

  /**
   * Copies the {@code project} fixture (managed and hand-written tests, support and main sources)
   * to {@code dir} and returns its layout.
   */
  static ProjectLayout copyProject(final Path dir) throws IOException {
    copy(resource("/project"), dir);
    return projectLayout(dir);
  }

  /** The layout of a project with the default Testotter source sets. */
  static ProjectLayout projectLayout(final Path dir) {
    return new ProjectLayout(
        dir,
        List.of(dir.resolve("src/main/java")),
        List.of(dir.resolve("src/testotterSupport/java")),
        List.of(dir.resolve("src/testotterTest/java")),
        List.of(dir.resolve("src/test/java")),
        List.of(),
        List.of());
  }

  private static Path copy(final Path source, final Path target) throws IOException {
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
        projectDir(mainSources),
        mainSources,
        List.of(),
        List.of(),
        List.of(),
        classpath,
        List.of());
  }

  static ProjectLayout testLayout(final List<Path> managed, final List<Path> handWritten) {
    return new ProjectLayout(
        projectDir(managed), List.of(), List.of(), managed, handWritten, List.of(), List.of());
  }

  static ProjectLayout layout(final Path main) {
    return layout(List.of(main), List.of());
  }

  /**
   * The project directory of a copied fixture: the directory above {@code src/<set>/java}. The
   * working directory is not used, because on Windows it may be on another drive than the temporary
   * directory, and paths on different drives cannot be made relative to each other.
   */
  private static Path projectDir(final List<Path> roots) {
    if (!roots.isEmpty()) {
      final Path root = roots.get(0).toAbsolutePath().normalize();
      if (root.getNameCount() >= 3 && root.getParent().getParent().endsWith("src")) {
        return root.getParent().getParent().getParent();
      }
    }
    return Path.of(".");
  }
}
