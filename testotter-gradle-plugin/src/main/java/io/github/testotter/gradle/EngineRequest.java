package io.github.testotter.gradle;

import io.github.testotter.engine.EngineEnvironment;
import io.github.testotter.engine.TestotterEngine;
import io.github.testotter.engine.extension.ExtensionSource;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.lang.ProjectLayout;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * Everything an engine operation of the plugin needs, as plain values, so that the tasks and the
 * worker of {@code testotterGenerate} (LLD §16.5) create the engine the same way: the plugin class
 * path is the built-in extension source, the {@code testotterExtensions} JARs an external one.
 *
 * @param projectDir the project directory
 * @param configFile the configuration file, when the build script sets one
 * @param overrides the DSL overrides by key
 * @param steeringPacks the resolved {@code testotterSteering} JARs
 * @param extensionJars the {@code testotterExtensions} JARs
 * @param layout the layout from the source sets
 * @param outputDir where the engine writes its reports, {@code build/testotter}
 * @param clock the clock of the engine
 * @param warnings receives the warnings of the engine
 */
record EngineRequest(
    Path projectDir,
    Optional<Path> configFile,
    Map<String, Object> overrides,
    List<File> steeringPacks,
    List<File> extensionJars,
    ProjectLayout layout,
    Path outputDir,
    Clock clock,
    Consumer<String> warnings) {

  /** Copies the collections. */
  EngineRequest {
    overrides = Map.copyOf(overrides);
    steeringPacks = List.copyOf(steeringPacks);
    extensionJars = List.copyOf(extensionJars);
  }

  /**
   * Runs an operation on a new engine and closes it, and the extension class loader.
   *
   * @param environment adds to the environment, for example the generation service
   * @param operation the operation
   * @return its result
   * @throws org.gradle.api.GradleException with the code and hint of a Testotter error
   */
  <T> T run(
      final UnaryOperator<EngineEnvironment> environment,
      final Function<TestotterEngine, T> operation) {
    try (URLClassLoader extensions = EngineClassLoaders.extensions(extensionJars)) {
      final EngineEnvironment env =
          environment.apply(
              new EngineEnvironment(
                  projectDir,
                  Optional.of(layout),
                  layout.compileClasspath(),
                  outputDir,
                  List.of(
                      ExtensionSource.builtIn(EngineClassLoaders.plugin()),
                      ExtensionSource.external(extensions)),
                  clock,
                  warnings,
                  System.getProperty("user.name", "unknown")));
      try (TestotterEngine engine =
          TestotterEngine.create(
              ProjectConfig.load(projectDir, configFile, overrides, steeringPacks), env)) {
        return operation.apply(engine);
      }
    } catch (TestotterException e) {
      throw TestotterConfigTask.failure(e);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot close the extension class loader", e);
    }
  }

  /** The paths of files. */
  static List<Path> paths(final Collection<File> files) {
    return files.stream().map(File::toPath).toList();
  }
}
