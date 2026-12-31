package io.github.testotter.gradle;

import io.github.testotter.model.ClauseId;
import java.nio.file.Path;
import java.util.List;
import javax.inject.Inject;
import org.gradle.api.InvalidUserDataException;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Classpath;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.Nested;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.UntrackedTask;
import org.gradle.api.tasks.options.Option;
import org.gradle.jvm.toolchain.JavaLauncher;
import org.gradle.workers.ProcessWorkerSpec;
import org.gradle.workers.WorkQueue;
import org.gradle.workers.WorkerExecutionException;
import org.gradle.workers.WorkerExecutor;

/**
 * {@code testotterGenerate [--spec=<path>]… [--clause=<id>]… [--force] [--tdd] [--strict] [--plan]
 * [--debug-prompts]} (LLD §10, §16.4, §16.5): generates managed tests with the configured agent.
 * The work runs in a worker JVM over {@code testotterGenerator} with the formatter's JVM flags, on
 * the project's Java toolchain. {@code --plan} is the engine's dry run: Gradle's own {@code
 * --dry-run} would skip the task.
 */
@UntrackedTask(because = "writes managed tests, lock files and reports in the project")
public abstract class TestotterGenerateTask extends TestotterEngineTask {

  /** The oldest Java version the worker runs on (LLD O3). */
  static final int MINIMUM_JAVA = 21;

  /** The package of Gradle's wrapper of a failed work item. */
  private static final String WORKER_INTERNALS = "org.gradle.workers.internal.";

  /** Creates the task; Gradle instantiates it. */
  public TestotterGenerateTask() {
    // Properties are set by the plugin and from the command line.
  }

  /**
   * Runs the worker. Gradle implements the abstract getter in the class it generates for the task
   * and injects the service there (Gradle's documented idiom), which Error Prone cannot see.
   *
   * @return the worker executor
   */
  @Inject
  @SuppressWarnings("JavaxInjectOnAbstractMethod")
  protected abstract WorkerExecutor getWorkerExecutor();

  /**
   * The generation class path ({@code testotterGenerator}).
   *
   * @return the JARs
   */
  @Classpath
  public abstract ConfigurableFileCollection getGeneratorClasspath();

  /**
   * The compile class path of the generated tests: {@code main}'s classes and {@code
   * testotterTestCompileClasspath}.
   *
   * @return the class path
   */
  @Classpath
  public abstract ConfigurableFileCollection getCompileClasspath();

  /**
   * The runtime class path of the generated tests: {@code main}'s classes and {@code
   * testotterTestRuntimeClasspath}.
   *
   * @return the class path
   */
  @Classpath
  public abstract ConfigurableFileCollection getTestRuntimeClasspath();

  /**
   * The compile class path of the generated integration tests: {@code main}'s classes and {@code
   * testotterIntegrationTestCompileClasspath}.
   *
   * @return the class path
   */
  @Classpath
  public abstract ConfigurableFileCollection getIntegrationCompileClasspath();

  /**
   * The runtime class path of the generated integration tests: {@code main}'s classes and {@code
   * testotterIntegrationTestRuntimeClasspath}.
   *
   * @return the class path
   */
  @Classpath
  public abstract ConfigurableFileCollection getIntegrationRuntimeClasspath();

  /**
   * The Java launcher of the worker, the project's toolchain by default.
   *
   * @return the launcher
   */
  @Nested
  public abstract Property<JavaLauncher> getJavaLauncher();

  /**
   * The specs to generate, relative to the project directory.
   *
   * @return the paths
   */
  @Internal
  @Option(option = "spec", description = "Only this specification, inside the project; repeatable.")
  public abstract ListProperty<String> getSpecs();

  /**
   * The clauses to generate.
   *
   * @return the IDs
   */
  @Internal
  @Option(option = "clause", description = "Only this clause; repeatable.")
  public abstract ListProperty<String> getClauses();

  /**
   * Regenerates clauses that are up to date.
   *
   * @return the flag
   */
  @Internal
  @Option(option = "force", description = "Regenerate clauses that are up to date.")
  public abstract Property<Boolean> getForce();

  /**
   * Generates red tests for pending clauses.
   *
   * @return the flag
   */
  @Internal
  @Option(option = "tdd", description = "Generate red tests for pending clauses.")
  public abstract Property<Boolean> getTdd();

  /**
   * Fails if a clause is ambiguous, failed, blocked or skipped by the budget.
   *
   * @return the flag
   */
  @Internal
  @Option(
      option = "strict",
      description = "Fail if a clause is ambiguous, failed, blocked or skipped by the budget.")
  public abstract Property<Boolean> getStrict();

  /**
   * Plans and renders the prompts, and writes only the report: the engine's dry run.
   *
   * @return the flag
   */
  @Internal
  @Option(option = "plan", description = "Plan and render the prompts; write only the report.")
  public abstract Property<Boolean> getPlan();

  /**
   * Keeps every prompt under {@code build/testotter/generate/prompts}.
   *
   * @return the flag
   */
  @Internal
  @Option(
      option = "debug-prompts",
      description = "Keep every prompt under build/testotter/generate/prompts.")
  public abstract Property<Boolean> getDebugPrompts();

  /** Generates in the worker and waits for it. */
  @TaskAction
  public void generate() {
    final List<String> specs = specs();
    final List<String> clauses = clauses();
    checkJava(getJavaLauncher().get().getMetadata().getLanguageVersion().asInt());
    final WorkQueue queue = getWorkerExecutor().processIsolation(this::worker);
    queue.submit(GenerateWork.class, parameters -> parameters(parameters, specs, clauses));
    try {
      queue.await();
    } catch (WorkerExecutionException e) {
      throw unwrap(e);
    }
  }

  /** The worker JVM: {@code testotterGenerator} in front, the toolchain and the formatter flags. */
  void worker(final ProcessWorkerSpec spec) {
    spec.getClasspath().from(getGeneratorClasspath());
    spec.forkOptions(fork -> {
      fork.setExecutable(getJavaLauncher().get().getExecutablePath().getAsFile());
      fork.jvmArgs(FormatterFlags.JVM_ARGS);
    });
  }

  /** Fills the parameters of the worker. */
  void parameters(
      final GenerateWork.Parameters parameters,
      final List<String> specs,
      final List<String> clauses) {
    parameters.getProjectDir().set(getProjectDir());
    parameters.getConfigFile().set(getConfigFile());
    parameters.getOverrides().set(getOverrides());
    parameters.getSteeringPacks().from(getSteeringPacks());
    parameters.getExtensionJars().from(getExtensionJars());
    parameters.getMainSources().from(getMainSources());
    parameters.getSupportSources().from(getSupportSources());
    parameters.getManagedTestSources().from(getManagedTestSources());
    parameters.getHandWrittenTestSources().from(getHandWrittenTestSources());
    parameters.getCompileClasspath().from(getCompileClasspath());
    parameters.getTestRuntimeClasspath().from(getTestRuntimeClasspath());
    parameters.getIntegrationCompileClasspath().from(getIntegrationCompileClasspath());
    parameters.getIntegrationRuntimeClasspath().from(getIntegrationRuntimeClasspath());
    parameters.getOutputDir().set(getOutputDir());
    parameters.getSpecs().set(specs);
    parameters.getClauses().set(clauses);
    parameters.getForce().set(getForce().orElse(false));
    parameters.getTdd().set(getTdd().orElse(false));
    parameters.getStrict().set(getStrict().orElse(false));
    parameters.getPlan().set(getPlan().orElse(false));
    parameters.getDebugPrompts().set(getDebugPrompts().orElse(false));
  }

  /** The {@code --spec} values, project-relative with {@code /}. */
  List<String> specs() {
    final Path dir = getProjectDir().get().getAsFile().toPath();
    return getSpecs().get().stream().map(spec -> ProjectPaths.spec(dir, spec)).toList();
  }

  /** The {@code --clause} values, checked. */
  List<String> clauses() {
    try {
      return getClauses().get().stream().map(id -> new ClauseId(id).value()).toList();
    } catch (IllegalArgumentException e) {
      throw new InvalidUserDataException("--clause: " + e.getMessage(), e);
    }
  }

  /** The worker runs the plugin and the generated tests, so it needs Java 21 or newer. */
  static void checkJava(final int version) {
    if (version < MINIMUM_JAVA) {
      throw new InvalidUserDataException(
          "testotterGenerate runs on the project's Java toolchain, which is Java "
              + version
              + "; it needs Java "
              + MINIMUM_JAVA
              + " or newer");
    }
  }

  /**
   * The failure of the work as the task's failure, without Gradle's wrappers ({@link
   * WorkerExecutionException} and the work item's "A failure occurred while executing"), so the
   * report reads like that of the other tasks.
   */
  static RuntimeException unwrap(final WorkerExecutionException e) {
    Throwable failure = e;
    while (failure.getCause() != null && wrapper(failure)) {
      failure = failure.getCause();
    }
    return failure instanceof RuntimeException cause && !wrapper(cause) ? cause : e;
  }

  private static boolean wrapper(final Throwable failure) {
    return failure instanceof WorkerExecutionException
        || failure.getClass().getName().startsWith(WORKER_INTERNALS);
  }
}
