package io.github.testotter.credentials.aws;

import io.github.testotter.engine.EngineEnvironment;
import io.github.testotter.engine.TestotterEngine;
import io.github.testotter.engine.VerifyOptions;
import io.github.testotter.engine.config.ConfigLoader;
import io.github.testotter.engine.config.ConfigOverrides;
import io.github.testotter.engine.extension.ExtensionSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/** Runs {@code verify} on a copy of the {@code refunds} fixture project; loaded reflectively. */
public final class VerifyRunner {

  private VerifyRunner() {}

  /**
   * Copies the fixture into a directory and verifies it, with this class's loader as the built-in
   * extension source.
   *
   * @param dir an empty directory
   * @return whether verify failed
   * @throws IOException if the fixture cannot be copied
   */
  // The engine must discover extensions through the recording loader that defined this class.
  @SuppressWarnings("PMD.UseProperClassLoader")
  public static boolean verify(final Path dir) throws IOException {
    final Path project = dir.resolve("refunds");
    copy(
        Path.of(System.getProperty("testotter.pipelineFixtures")).resolve("projects/refunds"),
        project);
    final ExtensionSource source = ExtensionSource.builtIn(VerifyRunner.class.getClassLoader());
    try (TestotterEngine engine =
        TestotterEngine.create(
            ConfigLoader.parse(
                "testotter: 1\n", ConfigLoader.DEFAULT_FILE, ConfigOverrides.none("test")),
            EngineEnvironment.of(project, List.of(source)))) {
      return engine.verify(new VerifyOptions()).failed();
    }
  }

  private static void copy(final Path from, final Path to) throws IOException {
    try (Stream<Path> files = Files.walk(from)) {
      for (final Path file : files.toList()) {
        final Path target = to.resolve(from.relativize(file).toString());
        if (Files.isDirectory(file)) {
          Files.createDirectories(target);
        } else {
          Files.copy(file, target);
        }
      }
    }
  }
}
