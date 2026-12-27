package io.github.testotter.engine;

import io.github.testotter.engine.extension.ExtensionSource;
import io.github.testotter.spi.lang.ProjectLayout;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * What a front end supplies to the engine (LLD §25.1).
 *
 * @param projectDir the project root
 * @param layout the source layout; empty to derive it from {@code layout} in the configuration
 * @param compileClasspath the compile class path for subject and support resolution, used when the
 *     layout is derived from the configuration
 * @param outputDir where reports are written, normally {@code build/testotter}
 * @param extensionSources the class loaders to discover extensions in, built-in sources first
 * @param clock the clock for timestamps and the pending evaluation date
 * @param warnings receives warnings, such as a failing report sink or a missing test report
 *     directory
 * @param user the OS user or CI identity, for audit records
 */
public record EngineEnvironment(
    Path projectDir,
    Optional<ProjectLayout> layout,
    List<Path> compileClasspath,
    Path outputDir,
    List<ExtensionSource> extensionSources,
    Clock clock,
    Consumer<String> warnings,
    String user) {

  /** Rejects missing components and copies the lists. */
  public EngineEnvironment {
    Objects.requireNonNull(projectDir, "projectDir");
    Objects.requireNonNull(layout, "layout");
    compileClasspath = List.copyOf(compileClasspath);
    Objects.requireNonNull(outputDir, "outputDir");
    extensionSources = List.copyOf(extensionSources);
    Objects.requireNonNull(clock, "clock");
    Objects.requireNonNull(warnings, "warnings");
    Objects.requireNonNull(user, "user");
  }

  /**
   * Returns an environment with defaults: layout from the configuration, no compile class path,
   * output to {@code build/testotter}, the UTC system clock, warnings dropped and the OS user.
   *
   * @param projectDir the project root
   * @param extensionSources the class loaders to discover extensions in
   * @return the environment
   */
  public static EngineEnvironment of(
      final Path projectDir, final List<ExtensionSource> extensionSources) {
    return new EngineEnvironment(
        projectDir,
        Optional.empty(),
        List.of(),
        projectDir.resolve("build/testotter"),
        extensionSources,
        Clock.systemUTC(),
        warning -> {},
        System.getProperty("user.name", "unknown"));
  }

  /**
   * Returns a copy with another layout.
   *
   * @param newLayout the layout
   * @return the copy
   */
  public EngineEnvironment withLayout(final ProjectLayout newLayout) {
    return new EngineEnvironment(
        projectDir,
        Optional.of(newLayout),
        compileClasspath,
        outputDir,
        extensionSources,
        clock,
        warnings,
        user);
  }

  /**
   * Returns a copy with another clock.
   *
   * @param newClock the clock
   * @return the copy
   */
  public EngineEnvironment withClock(final Clock newClock) {
    return new EngineEnvironment(
        projectDir,
        layout,
        compileClasspath,
        outputDir,
        extensionSources,
        newClock,
        warnings,
        user);
  }

  /**
   * Returns a copy with another warning receiver.
   *
   * @param newWarnings receives warnings
   * @return the copy
   */
  public EngineEnvironment withWarnings(final Consumer<String> newWarnings) {
    return new EngineEnvironment(
        projectDir,
        layout,
        compileClasspath,
        outputDir,
        extensionSources,
        clock,
        newWarnings,
        user);
  }
}
