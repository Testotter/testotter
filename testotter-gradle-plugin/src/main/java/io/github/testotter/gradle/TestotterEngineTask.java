package io.github.testotter.gradle;

import io.github.testotter.engine.TestotterEngine;
import io.github.testotter.spi.lang.ProjectLayout;
import java.io.File;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.FileCollection;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Classpath;
import org.gradle.api.tasks.IgnoreEmptyDirectories;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.work.DisableCachingByDefault;

/**
 * A task that runs a deterministic engine operation (LLD §16.4, §25.1). The plugin class path is
 * the built-in extension source, {@code testotterExtensions} an external one; steering packs come
 * from {@code testotterSteering}; the layout comes from the source sets.
 */
@DisableCachingByDefault(because = "Abstract base class: each engine task declares its own caching")
public abstract class TestotterEngineTask extends DefaultTask {

  /** Creates the task; Gradle instantiates it. */
  public TestotterEngineTask() {
    // Properties are set by the plugin.
  }

  /**
   * The project directory.
   *
   * @return the directory
   */
  @Internal
  public abstract DirectoryProperty getProjectDir();

  /**
   * The configuration file, when the build script sets one.
   *
   * @return the file
   */
  @Internal
  public abstract RegularFileProperty getConfigFile();

  /**
   * The DSL overrides by key.
   *
   * @return the overrides
   */
  @Internal
  public abstract MapProperty<String, Object> getOverrides();

  /**
   * The effective configuration as {@code testotterConfig} prints it; an input, so that any value
   * from the file or the DSL invalidates the result.
   *
   * @return the rendered configuration
   */
  @Input
  public abstract Property<String> getConfiguration();

  /**
   * The files the engine reads: specs, steering, locks, baseline and sources, relative to the
   * project directory.
   *
   * @return the files
   */
  @InputFiles
  @PathSensitive(PathSensitivity.RELATIVE)
  @IgnoreEmptyDirectories
  public abstract ConfigurableFileCollection getSources();

  /**
   * The steering pack JARs ({@code testotterSteering}).
   *
   * @return the JARs
   */
  @Classpath
  public abstract ConfigurableFileCollection getSteeringPacks();

  /**
   * The extension JARs ({@code testotterExtensions}).
   *
   * @return the JARs
   */
  @Classpath
  public abstract ConfigurableFileCollection getExtensionJars();

  /**
   * The main source directories.
   *
   * @return the directories
   */
  @Internal
  public abstract ConfigurableFileCollection getMainSources();

  /**
   * The {@code testotterSupport} source directories.
   *
   * @return the directories
   */
  @Internal
  public abstract ConfigurableFileCollection getSupportSources();

  /**
   * The managed test source directories.
   *
   * @return the directories
   */
  @Internal
  public abstract ConfigurableFileCollection getManagedTestSources();

  /**
   * The hand-written test source directories.
   *
   * @return the directories
   */
  @Internal
  public abstract ConfigurableFileCollection getHandWrittenTestSources();

  /**
   * Where the engine writes its reports, {@code build/testotter}.
   *
   * @return the directory
   */
  @Internal
  public abstract DirectoryProperty getOutputDir();

  /** The compile class path for symbol lookups; none unless the operation needs one. */
  List<Path> compileClasspath() {
    return List.of();
  }

  /** The clock of the engine. */
  Clock clock() {
    return Clock.systemUTC();
  }

  /** Logs a warning of the engine, such as a failing report sink. */
  void warn(final String warning) {
    getLogger().warn("warning: {}", warning);
  }

  /** Runs an operation on a new engine and closes it, and the extension class loader. */
  <T> T run(final Function<TestotterEngine, T> operation) {
    return request().run(UnaryOperator.identity(), operation);
  }

  /** The engine request of this task, with its layout and compile class path. */
  EngineRequest request() {
    final Path projectDir = getProjectDir().get().getAsFile().toPath();
    return new EngineRequest(
        projectDir,
        file(getConfigFile()),
        getOverrides().get(),
        List.copyOf(getSteeringPacks().getFiles()),
        List.copyOf(getExtensionJars().getFiles()),
        new ProjectLayout(
            projectDir,
            files(getMainSources()),
            files(getSupportSources()),
            files(getManagedTestSources()),
            files(getHandWrittenTestSources()),
            compileClasspath(),
            List.of()),
        getOutputDir().get().getAsFile().toPath(),
        clock(),
        this::warn);
  }

  /** The file of a property, if it is set. */
  static Optional<Path> file(final RegularFileProperty property) {
    return Optional.ofNullable(property.getAsFile().getOrNull()).map(File::toPath);
  }

  static List<Path> files(final FileCollection files) {
    return files.getFiles().stream().map(File::toPath).toList();
  }
}
