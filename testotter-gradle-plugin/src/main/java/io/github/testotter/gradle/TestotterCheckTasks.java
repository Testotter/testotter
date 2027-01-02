package io.github.testotter.gradle;

import java.util.List;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.file.Directory;
import org.gradle.api.plugins.JavaBasePlugin;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.TaskContainer;
import org.gradle.api.tasks.TaskProvider;

/**
 * Registers the engine tasks (LLD §16.4): {@code testotterLint}, {@code testotterVerify} and {@code
 * testotterCoverage}, which {@code check} depends on, and the manual {@code testotterBaseline} and
 * {@code testotterImpact}.
 */
final class TestotterCheckTasks {

  static final String LINT_TASK = "testotterLint";
  static final String VERIFY_TASK = "testotterVerify";
  static final String COVERAGE_TASK = "testotterCoverage";
  static final String BASELINE_TASK = "testotterBaseline";
  static final String IMPACT_TASK = "testotterImpact";
  static final String LOCK_TASK = "testotterLock";

  private TestotterCheckTasks() {}

  static void register(final Project project, final EngineTaskSetup setup) {
    final TaskContainer tasks = project.getTasks();
    final TaskProvider<TestotterLintTask> lint =
        tasks.register(
            LINT_TASK,
            TestotterLintTask.class,
            task -> {
              setup.engine(task, "Checks the specifications against the lint rules.");
              task.getCompileClasspath().from(setup.sourceSets().main().getCompileClasspath());
              task.getReport().set(task.getOutputDir().file("lint/lint.json"));
            });
    final TaskProvider<TestotterVerifyTask> verify =
        tasks.register(
            VERIFY_TASK,
            TestotterVerifyTask.class,
            task -> {
              setup.dated(task, "Checks that the managed tests match the specifications.");
              task.getReport().set(task.getOutputDir().file("verify/verify.json"));
            });
    final TaskProvider<TestotterCoverageTask> coverage =
        tasks.register(
            COVERAGE_TASK, TestotterCoverageTask.class, task -> coverage(project, setup, task));
    tasks
        .named(JavaBasePlugin.CHECK_TASK_NAME)
        .configure(check -> check.dependsOn(lint, verify, coverage));
    tasks.register(
        BASELINE_TASK,
        TestotterBaselineTask.class,
        task -> setup.engine(task, "Records the hand-written tests that have no clause."));
    tasks.register(
        IMPACT_TASK,
        TestotterImpactTask.class,
        task -> setup.engine(task, "Lists the clauses whose generation inputs changed."));
    tasks.register(
        LOCK_TASK,
        TestotterLockTask.class,
        task -> setup.engine(task, "Locks hand-edited managed tests and migrates clause renames."));
  }

  /**
   * Coverage reads the reports of the test tasks without depending on them, so {@code check} runs
   * only {@code testotterTest}; with pending enabled it depends on {@code testotterPendingTest}.
   */
  private static void coverage(
      final Project project, final EngineTaskSetup setup, final TestotterCoverageTask task) {
    setup.dated(task, "Reports how well the tests cover the clauses.");
    final TaskContainer tasks = project.getTasks();
    final List<String> tests =
        List.of(
            TestotterSourceSets.UNIT_NAME,
            TestotterSourceSets.INTEGRATION_NAME,
            TestotterTestTasks.PENDING_TASK);
    task.mustRunAfter(tests.stream().map(tasks::named).toList());
    final Provider<List<Task>> pending =
        setup
            .config()
            .map(c ->
                c.verify().pendingEnabled()
                    ? List.of(tasks.getByName(TestotterTestTasks.PENDING_TASK))
                    : List.of());
    task.dependsOn(pending);
    task.getUnitResults().set(results(project, TestotterSourceSets.UNIT_NAME));
    task.getOtherResults()
        .from(
            results(project, TestotterSourceSets.INTEGRATION_NAME),
            results(project, TestotterTestTasks.PENDING_TASK));
    task.getReportDir().set(task.getOutputDir().dir("coverage"));
  }

  private static Provider<Directory> results(final Project project, final String testTask) {
    return project.getLayout().getBuildDirectory().dir(OpenTestReporting.RESULTS + testTask);
  }
}
