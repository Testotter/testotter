package io.github.testotter.generate.orchestrate;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import javax.tools.ToolProvider;

/** File helpers of the loop tests. */
final class ProjectFiles {

  private ProjectFiles() {}

  /** The class path a user's managed tests see: JUnit, AssertJ and testotter-junit. */
  static List<Path> generatedTestClasspath() {
    return Arrays.stream(
            System.getProperty("testotter.generatedTestClasspath").split(File.pathSeparator))
        .map(Path::of)
        .toList();
  }

  static void compileMain(final Path classes) {
    try {
      Files.createDirectories(classes);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    final Path source =
        classes.getParent().getParent().resolve("src/main/java/com/acme/RefundService.java");
    final int status =
        ToolProvider.getSystemJavaCompiler()
            .run(null, null, null, "-d", classes.toString(), source.toString());
    if (status != 0) {
      throw new IllegalStateException("cannot compile " + source);
    }
  }

  static void delete(final Path file) {
    try {
      Files.deleteIfExists(file);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static boolean isEmpty(final Path dir) {
    if (!Files.exists(dir)) {
      return true;
    }
    try (Stream<Path> files = Files.list(dir)) {
      return files.findAny().isEmpty();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
