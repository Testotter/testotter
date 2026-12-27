package io.github.testotter.gradle;

import io.github.testotter.engine.BaselineOptions;
import io.github.testotter.engine.BaselineResult;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.UntrackedTask;

/**
 * {@code testotterBaseline} (LLD §11.2, §16.4): records the hand-written tests that have no clause
 * in the baseline file, {@code testotter/baseline.json} by default.
 */
@UntrackedTask(because = "writes the baseline file into the project")
public abstract class TestotterBaselineTask extends TestotterEngineTask {

  /** Creates the task; Gradle instantiates it. */
  public TestotterBaselineTask() {
    // Properties are set by the plugin.
  }

  /** Writes the baseline. */
  @TaskAction
  public void baseline() {
    final BaselineResult result = run(engine -> engine.baseline(new BaselineOptions()));
    getLogger()
        .lifecycle(
            "Testotter baseline: {} has {} test(s), {} added, {} removed",
            result.file(),
            result.baseline().tests().size(),
            result.added().size(),
            result.removed().size());
  }
}
