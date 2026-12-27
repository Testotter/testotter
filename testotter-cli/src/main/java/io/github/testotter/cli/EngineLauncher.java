package io.github.testotter.cli;

import io.github.testotter.engine.EngineEnvironment;
import io.github.testotter.engine.TestotterEngine;
import io.github.testotter.engine.config.ConfigLoader;
import io.github.testotter.engine.config.ConfigOverrides;
import io.github.testotter.engine.extension.ExtensionSource;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import picocli.CommandLine;

/**
 * Creates the engine of a command (LLD §27): the configuration of the project, the CLI's own class
 * path ({@code lib/}) as the built-in extension source and every {@code --extensions-dir} as an
 * external one.
 */
final class EngineLauncher {

  private EngineLauncher() {}

  static TestotterEngine open(
      final CommandLine command, final CommonOptions options, final CliContext context) {
    final Path projectDir = options.projectDir();
    final List<ExtensionSource> sources = new ArrayList<>();
    sources.add(ExtensionSource.builtIn(Thread.currentThread().getContextClassLoader()));
    for (final Path dir : options.extensionsDirs()) {
      sources.add(ExtensionSource.external(jars(command, projectDir.resolve(dir))));
    }
    final EngineEnvironment env =
        new EngineEnvironment(
            projectDir,
            Optional.empty(),
            classpath(projectDir, options.classpath()),
            projectDir.resolve("build/testotter"),
            sources,
            context.clock(),
            warning -> context.err().print("warning: " + warning + "\n"),
            System.getProperty("user.name", "unknown"));
    return TestotterEngine.create(
        ConfigLoader.load(projectDir, options.config(), ConfigOverrides.none("cli")), env);
  }

  /** The entries of {@code --classpath}, split at the platform path separator. */
  static List<Path> classpath(final Path projectDir, final String classpath) {
    return Arrays.stream(classpath.split(File.pathSeparator, -1))
        .filter(entry -> !entry.isBlank())
        .map(projectDir::resolve)
        .toList();
  }

  /** A class loader over the JAR files of a directory, by file name. */
  private static ClassLoader jars(final CommandLine command, final Path dir) {
    if (!Files.isDirectory(dir)) {
      throw new CommandLine.ParameterException(
          command, "--extensions-dir " + slashes(dir) + " is not a directory");
    }
    try (Stream<Path> files = Files.list(dir)) {
      final URL[] urls =
          files
              .filter(file -> file.getFileName().toString().endsWith(".jar"))
              .sorted()
              .map(EngineLauncher::url)
              .toArray(URL[]::new);
      return new URLClassLoader(urls, Thread.currentThread().getContextClassLoader());
    } catch (IOException e) {
      throw new UncheckedIOException("cannot list " + dir, e);
    }
  }

  private static URL url(final Path file) {
    try {
      return file.toUri().toURL();
    } catch (MalformedURLException e) {
      throw new IllegalArgumentException(file.toString(), e);
    }
  }

  private static String slashes(final Path path) {
    return path.toString().replace('\\', '/');
  }
}
