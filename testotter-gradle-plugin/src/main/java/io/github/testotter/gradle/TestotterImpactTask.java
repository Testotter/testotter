package io.github.testotter.gradle;

import io.github.testotter.engine.ImpactEntry;
import io.github.testotter.engine.ImpactOptions;
import io.github.testotter.engine.ImpactResult;
import java.util.Locale;
import java.util.stream.Collectors;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.UntrackedTask;

/**
 * {@code testotterImpact} (LLD §16.4): in Phase 1, lists the {@code INPUTS_CHANGED} clauses with
 * the changed components of their generation inputs.
 */
@UntrackedTask(because = "prints a report and has no outputs")
public abstract class TestotterImpactTask extends TestotterEngineTask {

  /** Creates the task; Gradle instantiates it. */
  public TestotterImpactTask() {
    // Properties are set by the plugin.
  }

  /** Prints the impact report. */
  @TaskAction
  public void impact() {
    getLogger().lifecycle(text(run(engine -> engine.impact(new ImpactOptions()))));
  }

  /** One line per clause, then the count, like {@code testotter impact}. */
  static String text(final ImpactResult result) {
    final StringBuilder text = new StringBuilder(128);
    for (final ImpactEntry entry : result.clauses()) {
      text.append(entry.spec())
          .append(' ')
          .append(entry.clause().value())
          .append(": ")
          .append(
              entry.causes().stream()
                  .map(cause -> cause.name().toLowerCase(Locale.ROOT))
                  .collect(Collectors.joining(", ")))
          .append('\n');
    }
    return text.append("Testotter impact: ")
        .append(result.clauses().size())
        .append(" clause(s)")
        .toString();
  }
}
