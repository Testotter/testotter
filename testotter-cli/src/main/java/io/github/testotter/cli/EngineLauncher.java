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
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Creates the engine of a command (LLD §27.1): the configuration of the project, the CLI's own
 * class path ({@code lib/}) as the built-in extension source and every {@code --extensions-dir} as
 * an external one. Only {@code generate} opens the generation class path ({@code lib/generate/},
 * §25.3), a second built-in source that also provides the generation service.
 */
final class EngineLauncher {

  private EngineLauncher() {}

  /**
   * Opens the engine.
   *
   * @param paths resolves the path options
   * @param options the common options
   * @param context the streams, clock and working directory
   * @param runtimeClasspath the runtime class path of generated tests for {@code generate}; empty
   *     for the deterministic commands, which never open the generation class path
   * @return the engine and the class loaders to close with it
   */
  static LaunchedEngine open(
      final CliPaths paths,
      final CommonOptions options,
      final CliContext context,
      final Optional<String> runtimeClasspath) {
    final List<URLClassLoader> loaders = new ArrayList<>();
    boolean created = false;
    try {
      for (final Path dir : options.extensionsDirs()) {
        loaders.add(jars(paths.directory("--extensions-dir", dir)));
      }
      final List<ExtensionSource> sources = new ArrayList<>();
      sources.add(ExtensionSource.builtIn(Thread.currentThread().getContextClassLoader()));
      final Optional<Path> generationDir =
          runtimeClasspath.map(classpath -> GenerationClassPath.directory());
      final Optional<URLClassLoader> generation = generationDir.map(GenerationClassPath::open);
      generation.ifPresent(loader -> sources.add(ExtensionSource.builtIn(loader)));
      loaders.forEach(loader -> sources.add(ExtensionSource.external(loader)));
      generation.ifPresent(loaders::add);
      EngineEnvironment env = environment(paths, options, context, sources);
      if (generation.isPresent()) {
        env =
            env.withGenerationService(
                    GenerationClassPath.service(generation.get(), generationDir.get()))
                .withTestRuntimeClasspath(
                    classpath(paths, runtimeClasspath.get(), File.pathSeparator));
      }
      final Optional<Path> config =
          options.config().map(file -> Path.of(paths.inProject("--config", file)));
      final LaunchedEngine launched =
          new LaunchedEngine(
              TestotterEngine.create(
                  ConfigLoader.load(paths.projectDir(), config, ConfigOverrides.none("cli")), env),
              loaders);
      created = true;
      return launched;
    } finally {
      if (!created) {
        LaunchedEngine.close(loaders);
      }
    }
  }

  private static EngineEnvironment environment(
      final CliPaths paths,
      final CommonOptions options,
      final CliContext context,
      final List<ExtensionSource> sources) {
    final Path projectDir = paths.projectDir();
    return new EngineEnvironment(
        projectDir,
        Optional.empty(),
        classpath(paths, options.classpath(), File.pathSeparator),
        projectDir.resolve("build/testotter"),
        sources,
        context.clock(),
        warning -> context.err().print("warning: " + warning + "\n"),
        System.getProperty("user.name", "unknown"));
  }

  /**
   * The entries of {@code --classpath}, split at a path separator and resolved in the working
   * directory. Empty entries are skipped; entries that do not exist are kept, like {@code java
   * -cp}.
   */
  static List<Path> classpath(
      final CliPaths paths, final String classpath, final String separator) {
    return Arrays.stream(classpath.split(Pattern.quote(separator), -1))
        .filter(entry -> !entry.isBlank())
        .map(entry -> paths.resolve(Path.of(entry)))
        .toList();
  }

  /** A class loader over the JAR files of a directory, by file name. */
  static URLClassLoader jars(final Path dir) {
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
}
