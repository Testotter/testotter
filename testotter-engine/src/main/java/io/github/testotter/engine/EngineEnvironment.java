package io.github.testotter.engine;

import io.github.testotter.engine.extension.ExtensionSource;
import io.github.testotter.spi.generate.GenerationService;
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
 * @param testRuntimeClasspath the runtime class path of generated tests, used when the layout is
 *     derived from the configuration; only {@code generate} runs tests (LLD §9.5)
 * @param outputDir where reports are written, normally {@code build/testotter}
 * @param extensionSources the class loaders to discover extensions in, built-in sources first
 * @param clock the clock for timestamps and the pending evaluation date
 * @param warnings receives warnings, such as a failing report sink or a missing test report
 *     directory
 * @param user the OS user or CI identity, for audit records
 * @param generationService the generation pipeline, loaded from the isolated generation class path;
 *     empty unless the front end runs {@code generate} (LLD §25.3)
 */
public record EngineEnvironment(
    Path projectDir,
    Optional<ProjectLayout> layout,
    List<Path> compileClasspath,
    List<Path> testRuntimeClasspath,
    Path outputDir,
    List<ExtensionSource> extensionSources,
    Clock clock,
    Consumer<String> warnings,
    String user,
    Optional<GenerationService> generationService) {

  /** Rejects missing components and copies the lists. */
  public EngineEnvironment {
    Objects.requireNonNull(projectDir, "projectDir");
    Objects.requireNonNull(layout, "layout");
    compileClasspath = List.copyOf(compileClasspath);
    testRuntimeClasspath = List.copyOf(testRuntimeClasspath);
    Objects.requireNonNull(outputDir, "outputDir");
    extensionSources = List.copyOf(extensionSources);
    Objects.requireNonNull(clock, "clock");
    Objects.requireNonNull(warnings, "warnings");
    Objects.requireNonNull(user, "user");
    Objects.requireNonNull(generationService, "generationService");
  }

  /**
   * Creates an environment without a test runtime class path and without a generation service, for
   * the deterministic operations.
   *
   * @param projectDir the project root
   * @param layout the source layout, or empty
   * @param compileClasspath the compile class path
   * @param outputDir where reports are written
   * @param extensionSources the class loaders to discover extensions in
   * @param clock the clock
   * @param warnings receives warnings
   * @param user the audit user
   */
  public EngineEnvironment(
      final Path projectDir,
      final Optional<ProjectLayout> layout,
      final List<Path> compileClasspath,
      final Path outputDir,
      final List<ExtensionSource> extensionSources,
      final Clock clock,
      final Consumer<String> warnings,
      final String user) {
    this(
        projectDir,
        layout,
        compileClasspath,
        List.of(),
        outputDir,
        extensionSources,
        clock,
        warnings,
        user,
        Optional.empty());
  }

  /**
   * Returns an environment with defaults: layout from the configuration, no class paths, output to
   * {@code build/testotter}, the UTC system clock, warnings dropped, the OS user and no generation
   * service.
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
        testRuntimeClasspath,
        outputDir,
        extensionSources,
        clock,
        warnings,
        user,
        generationService);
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
        testRuntimeClasspath,
        outputDir,
        extensionSources,
        newClock,
        warnings,
        user,
        generationService);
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
        testRuntimeClasspath,
        outputDir,
        extensionSources,
        clock,
        newWarnings,
        user,
        generationService);
  }

  /**
   * Returns a copy with another test runtime class path.
   *
   * @param classpath the runtime class path of generated tests
   * @return the copy
   */
  public EngineEnvironment withTestRuntimeClasspath(final List<Path> classpath) {
    return new EngineEnvironment(
        projectDir,
        layout,
        compileClasspath,
        classpath,
        outputDir,
        extensionSources,
        clock,
        warnings,
        user,
        generationService);
  }

  /**
   * Returns a copy with a generation service (LLD §25.3).
   *
   * @param service the service, from the generation class loader
   * @return the copy
   */
  public EngineEnvironment withGenerationService(final GenerationService service) {
    return new EngineEnvironment(
        projectDir,
        layout,
        compileClasspath,
        testRuntimeClasspath,
        outputDir,
        extensionSources,
        clock,
        warnings,
        user,
        Optional.of(service));
  }
}
