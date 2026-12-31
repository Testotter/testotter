package io.github.testotter.gradle;

import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.logging.Logger;
import org.gradle.api.logging.Logging;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;
import org.gradle.workers.WorkAction;
import org.gradle.workers.WorkParameters;

/**
 * The work of {@code testotterGenerate} in its worker JVM (LLD §16.5), whose class path is the
 * plugin's own with {@code testotterGenerator} in front: runs {@code engine.generate}.
 */
public abstract class GenerateWork implements WorkAction<GenerateWork.Parameters> {

  /** Creates the work; Gradle instantiates it in the worker. */
  public GenerateWork() {
    // The parameters are injected.
  }

  @Override
  public void execute() {
    final Logger logger = Logging.getLogger(GenerateWork.class);
    GenerateRun.run(
        getParameters(), logger::lifecycle, warning -> logger.warn("warning: {}", warning));
  }

  /** What the task passes to the worker. */
  public interface Parameters extends WorkParameters {

    /**
     * The project directory.
     *
     * @return the directory
     */
    DirectoryProperty getProjectDir();

    /**
     * The configuration file, when the build script sets one.
     *
     * @return the file
     */
    RegularFileProperty getConfigFile();

    /**
     * The DSL overrides by key.
     *
     * @return the overrides
     */
    MapProperty<String, Object> getOverrides();

    /**
     * The steering pack JARs.
     *
     * @return the JARs
     */
    ConfigurableFileCollection getSteeringPacks();

    /**
     * The extension JARs.
     *
     * @return the JARs
     */
    ConfigurableFileCollection getExtensionJars();

    /**
     * The main source directories.
     *
     * @return the directories
     */
    ConfigurableFileCollection getMainSources();

    /**
     * The {@code testotterSupport} source directories.
     *
     * @return the directories
     */
    ConfigurableFileCollection getSupportSources();

    /**
     * The managed test source directories.
     *
     * @return the directories
     */
    ConfigurableFileCollection getManagedTestSources();

    /**
     * The hand-written test source directories.
     *
     * @return the directories
     */
    ConfigurableFileCollection getHandWrittenTestSources();

    /**
     * The compile class path of the generated tests.
     *
     * @return the class path
     */
    ConfigurableFileCollection getCompileClasspath();

    /**
     * The runtime class path of the generated tests.
     *
     * @return the class path
     */
    ConfigurableFileCollection getTestRuntimeClasspath();

    /**
     * The compile class path of the generated integration tests.
     *
     * @return the class path
     */
    ConfigurableFileCollection getIntegrationCompileClasspath();

    /**
     * The runtime class path of the generated integration tests.
     *
     * @return the class path
     */
    ConfigurableFileCollection getIntegrationRuntimeClasspath();

    /**
     * Where the engine writes its reports, {@code build/testotter}.
     *
     * @return the directory
     */
    DirectoryProperty getOutputDir();

    /**
     * The specs, project-relative with {@code /}; every spec when empty.
     *
     * @return the specs
     */
    ListProperty<String> getSpecs();

    /**
     * The clause IDs; every clause when empty.
     *
     * @return the IDs
     */
    ListProperty<String> getClauses();

    /**
     * {@code --force}.
     *
     * @return the flag
     */
    Property<Boolean> getForce();

    /**
     * {@code --tdd}.
     *
     * @return the flag
     */
    Property<Boolean> getTdd();

    /**
     * {@code --strict}.
     *
     * @return the flag
     */
    Property<Boolean> getStrict();

    /**
     * {@code --plan}: the engine's dry run.
     *
     * @return the flag
     */
    Property<Boolean> getPlan();

    /**
     * {@code --debug-prompts}.
     *
     * @return the flag
     */
    Property<Boolean> getDebugPrompts();
  }
}
