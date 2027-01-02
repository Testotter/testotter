package io.github.testotter.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.gradle.testkit.runner.GradleRunner;

/**
 * The example projects under {@code examples/} as a user builds them (plan T10.5), copied with the
 * Acme extension JAR next to them, the Testotter version of this build instead of the released one
 * they pin, and the staging repository in front of their repositories.
 */
final class ExampleProjects {

  /** The Testotter version the example build scripts pin: plugin and steering packs. */
  static final String PINNED = "0.3.0";

  private static final String PORTAL = "        gradlePluginPortal()\n";
  private static final String CENTRAL = "        mavenCentral()\n";

  private ExampleProjects() {}

  /** Copies {@code examples/<name>} to {@code <dir>/examples/<name>} and returns the copy. */
  static Path copy(final String name, final Path dir) {
    final Path examples = Path.of(System.getProperty("testotter.examples"));
    final Path project = dir.resolve("examples").resolve(name);
    copyTree(examples.resolve(name), project);
    final Path jar = Path.of(System.getProperty("testotter.sampleExtensionJar"));
    final Path libs = dir.resolve("examples/sample-extension/build/libs");
    try {
      Files.createDirectories(libs);
      if (!Files.exists(libs.resolve("sample-extension.jar"))) {
        Files.copy(jar, libs.resolve("sample-extension.jar"));
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    final String version = System.getProperty("testotter.version");
    final Path build = project.resolve("build.gradle.kts");
    final String script = FunctionalProjects.read(build);
    assertThat(script).contains("id(\"io.github.testotter\") version \"" + PINNED + "\"");
    FunctionalProjects.write(
        build,
        script
            .replace("version \"" + PINNED + "\"", "version \"" + version + "\"")
            .replace(":" + PINNED + "\")", ":" + version + "\")"));
    final String staging =
        "        maven { url = uri(\""
            + Path.of(System.getProperty("testotter.stagingRepo")).toUri()
            + "\") }\n";
    final Path settings = project.resolve("settings.gradle.kts");
    final String text = FunctionalProjects.read(settings);
    assertThat(text).contains(PORTAL).contains(CENTRAL);
    FunctionalProjects.write(
        settings, text.replace(PORTAL, staging + PORTAL).replace(CENTRAL, staging + CENTRAL));
    return project;
  }

  /** A runner that resolves the plugin like a user's build, from the repositories. */
  static GradleRunner runner(final Path project, final String... tasks) {
    final List<String> args = new ArrayList<>(List.of(tasks));
    args.addAll(List.of("--configuration-cache", "--warning-mode=fail", "--stacktrace"));
    return GradleRunner.create()
        .withProjectDir(project.toFile())
        .withArguments(args)
        .forwardOutput();
  }

  /** The file of the example in the repository, to compare a regenerated file with. */
  static String committed(final String name, final String file) {
    return FunctionalProjects.read(
        Path.of(System.getProperty("testotter.examples")).resolve(name).resolve(file));
  }

  private static void copyTree(final Path from, final Path to) {
    try (Stream<Path> files = Files.walk(from)) {
      for (final Path file : files.toList()) {
        final String relative = from.relativize(file).toString().replace('\\', '/');
        if ("build".equals(relative)
            || relative.startsWith("build/")
            || relative.startsWith(".gradle")) {
          continue;
        }
        final Path target = to.resolve(relative);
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
}
