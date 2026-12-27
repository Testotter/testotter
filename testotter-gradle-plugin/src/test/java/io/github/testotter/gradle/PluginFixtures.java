package io.github.testotter.gradle;

import io.github.testotter.gradle.dsl.TestotterExtension;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.gradle.api.Project;
import org.gradle.testfixtures.ProjectBuilder;

/** Projects with the plugin applied, for the task tests. */
final class PluginFixtures {

  private PluginFixtures() {}

  /**
   * A builder for a project in {@code dir}. The Gradle user home is shared and outside the
   * temporary directory: on Windows, Gradle keeps a file in it open after the test.
   */
  static ProjectBuilder builder(final Path dir) {
    return ProjectBuilder.builder()
        .withProjectDir(dir.toFile())
        .withGradleUserHomeDir(Path.of("build", "project-builder-home").toAbsolutePath().toFile());
  }

  /**
   * The temporary directory without links or short names, as Gradle resolves files (macOS {@code
   * /var} is {@code /private/var}, Windows {@code RUNNER~1} is {@code runneradmin}).
   */
  static Path real(final Path dir) {
    try {
      return dir.toRealPath();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** An empty project. */
  static Project project(final Path dir) {
    final Project project = builder(dir).build();
    project.getPluginManager().apply(TestotterPlugin.ID);
    return project;
  }

  /** A copy of the {@code refunds} fixture of the deterministic pipeline (plan T4.4). */
  static Project refunds(final Path dir) {
    final Path from = Path.of(System.getProperty("testotter.fixtures"), "refunds");
    try (Stream<Path> files = Files.walk(from)) {
      for (final Path file : files.toList()) {
        final Path target = dir.resolve(from.relativize(file).toString());
        if (Files.isDirectory(file)) {
          Files.createDirectories(target);
        } else {
          Files.copy(file, target);
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return project(dir);
  }

  static TestotterExtension dsl(final Project project) {
    return project.getExtensions().getByType(TestotterExtension.class);
  }

  static TestotterLintTask lint(final Project project) {
    return (TestotterLintTask) project.getTasks().getByName(TestotterCheckTasks.LINT_TASK);
  }

  static TestotterVerifyTask verify(final Project project) {
    return (TestotterVerifyTask) project.getTasks().getByName(TestotterCheckTasks.VERIFY_TASK);
  }

  /** Writes a UTF-8 file, creating its directory. */
  static void write(final Path file, final String text) {
    try {
      Files.createDirectories(file.getParent());
      Files.writeString(file, text, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** Reads a UTF-8 file. */
  static String read(final Path file) {
    try {
      return Files.readString(file, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
