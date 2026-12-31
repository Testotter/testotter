package io.github.testotter.gradle;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.gradle.testkit.runner.GradleRunner;

/** The TestKit projects under {@code src/functionalTest/resources/projects/}. */
final class FunctionalProjects {

  private FunctionalProjects() {}

  /**
   * Copies a project and writes its settings: {@code testotter-junit} comes from the staging
   * repository of this build, JUnit from Maven Central (LLD §20).
   */
  static Path copy(final String name, final Path dir) {
    try {
      copyTree(Path.of(FunctionalProjects.class.getResource("/projects/" + name).toURI()), dir);
    } catch (URISyntaxException e) {
      throw new IllegalStateException(e);
    }
    return settings(name, dir);
  }

  /**
   * Copies a fixture project of the deterministic pipeline (plan T4.4), which has no build script,
   * and writes its settings and the given build script.
   */
  static Path fixture(final String name, final Path dir, final String buildScript) {
    return settings(name, fixtureFiles(name, dir, buildScript));
  }

  /**
   * The files of a fixture project and its build script, without settings: the release smoke test
   * writes its own, without the staging repository.
   */
  static Path fixtureFiles(final String name, final Path dir, final String buildScript) {
    copyTree(Path.of(System.getProperty("testotter.fixtures"), name), dir);
    write(dir.resolve("build.gradle.kts"), buildScript);
    return dir;
  }

  /** Writes a file as UTF-8. */
  static void write(final Path file, final String text) {
    try {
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

  private static void copyTree(final Path from, final Path dir) {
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
  }

  /** The settings, with a local build cache of the project's own, so tests never share entries. */
  private static Path settings(final String name, final Path dir) {
    write(
        dir.resolve("settings.gradle.kts"),
        """
        rootProject.name = "%s"
        dependencyResolutionManagement {
            repositories {
                maven { url = uri("%s") }
                mavenCentral()
            }
        }
        buildCache {
            local {
                directory = file(".build-cache")
            }
        }
        """
            .formatted(
                name, Path.of(System.getProperty("testotter.stagingRepo")).toUri().toString()));
    return dir;
  }

  /** A runner with the configuration cache and deprecations as failures. */
  static GradleRunner runner(final Path project, final String... tasks) {
    final List<String> args = new ArrayList<>(List.of(tasks));
    args.addAll(List.of("--configuration-cache", "--warning-mode=fail", "--stacktrace"));
    return GradleRunner.create()
        .withProjectDir(project.toFile())
        .withPluginClasspath()
        .withArguments(args)
        .forwardOutput();
  }
}
