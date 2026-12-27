package io.github.testotter.gradle;

import io.github.testotter.core.lock.LockStore;
import io.github.testotter.engine.config.ConfigLoader;
import io.github.testotter.engine.config.ConfigOverrides;
import io.github.testotter.engine.config.TestotterConfig;
import io.github.testotter.gradle.dsl.TestotterExtension;
import io.github.testotter.model.TestotterException;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.gradle.api.Project;
import org.gradle.api.file.RegularFile;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Provider;

/**
 * The configuration of a project while Gradle configures the tasks (LLD §16.4): {@code
 * testotter.yaml}, or the file of {@code configFile}, read through Gradle so that the configuration
 * cache notices a change, merged with the DSL overrides. The tasks use it to declare their inputs;
 * they load the configuration again when they run.
 */
final class ProjectConfig {

  private ProjectConfig() {}

  /**
   * The configuration of a project.
   *
   * @param project the project
   * @param extension the DSL
   * @return the configuration; evaluating it fails with the code and hint of an invalid file
   */
  static Provider<TestotterConfig> of(final Project project, final TestotterExtension extension) {
    final Path projectDir = project.getProjectDir().toPath();
    final Provider<RegularFile> file =
        extension
            .getConfigFile()
            .orElse(project.getLayout().getProjectDirectory().file(ConfigLoader.DEFAULT_FILE));
    final Provider<String> yaml = project.getProviders().fileContents(file).getAsText();
    return project.provider(() -> {
      final ConfigOverrides overrides =
          new ConfigOverrides(DslOverrides.FRONT_END, DslOverrides.of(extension, projectDir));
      final Optional<Path> explicit =
          Optional.ofNullable(extension.getConfigFile().getAsFile().getOrNull()).map(File::toPath);
      return load(projectDir, explicit, file.get().getAsFile().toPath(), yaml, overrides);
    });
  }

  private static TestotterConfig load(
      final Path projectDir,
      final Optional<Path> explicit,
      final Path file,
      final Provider<String> yaml,
      final ConfigOverrides overrides) {
    try {
      return yaml.isPresent()
          ? ConfigLoader.parse(yaml.get(), name(projectDir, file), overrides)
          : ConfigLoader.load(projectDir, explicit, overrides);
    } catch (TestotterException e) {
      throw TestotterConfigTask.failure(e);
    }
  }

  /** The file name in configuration sources, like {@code ConfigLoader} shows it. */
  private static String name(final Path projectDir, final Path file) {
    final Path dir = projectDir.toAbsolutePath().normalize();
    final Path normalized = file.toAbsolutePath().normalize();
    return (normalized.startsWith(dir) ? dir.relativize(normalized) : normalized)
        .toString()
        .replace('\\', '/');
  }

  /**
   * The include patterns, relative to the project directory, of the files the deterministic tasks
   * read: spec roots, steering directories, lock files, the baseline and the source directories.
   * Paths outside the project are left out.
   *
   * @param config the configuration
   * @param projectDir the project directory
   * @param sourceDirs the source directories of the layout
   * @return the patterns
   */
  static List<String> inputPatterns(
      final TestotterConfig config, final Path projectDir, final Collection<File> sourceDirs) {
    final Path dir = projectDir.toAbsolutePath().normalize();
    final List<String> patterns = new ArrayList<>();
    Stream.of(
            config.specs().stream(),
            config.steering().dirs().stream(),
            Stream.of(LockStore.LOCK_DIRECTORY),
            sourceDirs.stream().map(File::getPath))
        .flatMap(paths -> paths)
        .map(path -> relative(dir, path))
        .flatMap(Optional::stream)
        .map(path -> path + "/**")
        .forEach(patterns::add);
    relative(dir, config.verify().orphans().baseline()).ifPresent(patterns::add);
    return List.copyOf(patterns);
  }

  private static Optional<String> relative(final Path dir, final String path) {
    final Path resolved = dir.resolve(path).normalize();
    if (!resolved.startsWith(dir) || resolved.equals(dir)) {
      return Optional.empty();
    }
    return Optional.of(dir.relativize(resolved).toString().replace('\\', '/'));
  }

  /**
   * Loads the configuration when a task runs. Steering packs, which the configuration names by
   * coordinates, become the paths of the resolved JARs.
   *
   * @param projectDir the project directory
   * @param configFile the configuration file, when the build script sets one
   * @param overrides the DSL overrides
   * @param packs the resolved {@code testotterSteering} JARs
   * @return the configuration
   * @throws org.gradle.api.GradleException with the code and hint of an invalid configuration
   */
  static TestotterConfig load(
      final Path projectDir,
      final RegularFileProperty configFile,
      final Map<String, Object> overrides,
      final Collection<File> packs) {
    final Map<String, Object> values = new TreeMap<>(overrides);
    if (!packs.isEmpty()) {
      values.put(
          "steering.packs",
          packs.stream().map(file -> file.getAbsolutePath().replace('\\', '/')).toList());
    }
    try {
      return ConfigLoader.load(
          projectDir,
          Optional.ofNullable(configFile.getAsFile().getOrNull()).map(File::toPath),
          new ConfigOverrides(DslOverrides.FRONT_END, values));
    } catch (TestotterException e) {
      throw TestotterConfigTask.failure(e);
    }
  }
}
