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
   * Copies a project and writes its settings: {@code testotter-junit} comes from the repository of
   * this build, JUnit from Maven Central (LLD §20).
   */
  static Path copy(final String name, final Path dir) {
    try {
      final Path from = Path.of(FunctionalProjects.class.getResource("/projects/" + name).toURI());
      try (Stream<Path> files = Files.walk(from)) {
        for (final Path file : files.toList()) {
          final Path target = dir.resolve(from.relativize(file).toString());
          if (Files.isDirectory(file)) {
            Files.createDirectories(target);
          } else {
            Files.copy(file, target);
          }
        }
      }
      Files.writeString(
          dir.resolve("settings.gradle.kts"),
          """
          rootProject.name = "%s"
          dependencyResolutionManagement {
              repositories {
                  maven { url = uri("%s") }
                  mavenCentral()
              }
          }
          """
              .formatted(
                  name, Path.of(System.getProperty("testotter.functionalRepo")).toUri().toString()),
          StandardCharsets.UTF_8);
      return dir;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (URISyntaxException e) {
      throw new IllegalStateException(e);
    }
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
