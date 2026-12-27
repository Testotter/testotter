package io.github.testotter.gradle;

import io.github.testotter.engine.config.ConfigLoader;
import io.github.testotter.engine.config.ConfigOverrides;
import io.github.testotter.engine.config.TestotterConfig;
import io.github.testotter.model.TestotterException;
import java.io.File;
import java.nio.file.Path;
import java.util.Optional;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

/**
 * {@code testotterConfig} (LLD §26.2): prints the effective configuration, one {@code key = value #
 * source} line per key, where the source is {@code default}, {@code <file>:<line>} or {@code
 * gradle}.
 */
@DisableCachingByDefault(because = "prints to the console and has no outputs")
public abstract class TestotterConfigTask extends DefaultTask {

  /** Creates the task; Gradle instantiates it. */
  public TestotterConfigTask() {
    // Never up to date: it has no outputs.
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

  /** Loads and prints the configuration. */
  @TaskAction
  public void print() {
    final String text = load().effective().render();
    getLogger().quiet(text.substring(0, text.length() - 1));
  }

  TestotterConfig load() {
    final Path projectDir = getProjectDir().get().getAsFile().toPath();
    final Optional<Path> configFile =
        Optional.ofNullable(getConfigFile().getAsFile().getOrNull()).map(File::toPath);
    try {
      return ConfigLoader.load(
          projectDir,
          configFile,
          new ConfigOverrides(DslOverrides.FRONT_END, getOverrides().get()));
    } catch (TestotterException e) {
      throw failure(e);
    }
  }

  /** A Gradle failure with the code and hint of a Testotter error. */
  static GradleException failure(final TestotterException e) {
    return new GradleException(e.getMessage() + " [" + e.code() + "]\nhint: " + e.hint(), e);
  }
}
