package io.github.testotter.cli;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.generate.GenerationService;
import java.net.URI;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.ServiceLoader;

/**
 * The generation class path of the distribution (LLD §25.3, §27): the JAR files of {@code
 * lib/generate/}, next to the CLI's own JAR. Only {@code testotter generate} opens it.
 */
final class GenerationClassPath {

  /** Overrides the directory, for example in tests or a repackaged distribution. */
  static final String DIRECTORY_PROPERTY = "testotter.generationClassPath";

  /** Generation is not available. */
  static final String UNAVAILABLE = "TOE-905";

  private static final String HINT =
      "use the testotter distribution, whose lib/generate/ holds testotter-generate and the agent"
          + " adapters, or set -D"
          + DIRECTORY_PROPERTY
          + " to such a directory";

  private GenerationClassPath() {}

  /**
   * The generation directory: the system property {@value #DIRECTORY_PROPERTY}, else {@code
   * generate/} next to the JAR or directory the CLI classes come from.
   */
  static Path directory() {
    return directory(Optional.ofNullable(System.getProperty(DIRECTORY_PROPERTY)));
  }

  /** The generation directory: the override, else {@code generate/} next to the CLI classes. */
  static Path directory(final Optional<String> override) {
    if (override.isPresent()) {
      return Path.of(override.get());
    }
    final Path home =
        Path.of(
            URI.create(
                GenerationClassPath.class
                    .getProtectionDomain()
                    .getCodeSource()
                    .getLocation()
                    .toString()));
    return home.resolveSibling("generate");
  }

  /**
   * Opens a class loader over the JAR files of the directory, by file name.
   *
   * @param dir the generation directory
   * @return the class loader, whose parent is the CLI's class loader
   * @throws TestotterException {@code TOE-905} if the directory does not exist
   */
  static URLClassLoader open(final Path dir) {
    if (!Files.isDirectory(dir)) {
      throw new TestotterException(
          UNAVAILABLE,
          "generation is not available: the generation class path "
              + CliPaths.slashes(dir)
              + " does not exist",
          HINT);
    }
    return EngineLauncher.jars(dir);
  }

  /**
   * Finds the generation service on the generation class path.
   *
   * @param loader the generation class loader
   * @param dir the generation directory, for the message
   * @return the first service
   * @throws TestotterException {@code TOE-905} if there is none
   */
  static GenerationService service(final ClassLoader loader, final Path dir) {
    return ServiceLoader.load(GenerationService.class, loader)
        .findFirst()
        .orElseThrow(() ->
            new TestotterException(
                UNAVAILABLE,
                "generation is not available: no generation service in " + CliPaths.slashes(dir),
                HINT));
  }
}
