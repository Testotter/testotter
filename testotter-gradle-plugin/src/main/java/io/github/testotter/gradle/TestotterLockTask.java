package io.github.testotter.gradle;

import io.github.testotter.engine.LockOptions;
import io.github.testotter.engine.LockRefusal;
import io.github.testotter.engine.LockResult;
import io.github.testotter.model.ClauseId;
import java.nio.file.Path;
import java.util.Optional;
import org.gradle.api.InvalidUserDataException;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.UntrackedTask;
import org.gradle.api.tasks.options.Option;

/**
 * {@code testotterLock --spec <path> [--clause <id>]} (LLD §11.1, §12.5, §16.4): accepts the
 * hand-written managed tests of a spec into its lock with {@code provenance.agent = "manual"} and
 * migrates renamed clauses. A refused clause fails the task, and nothing is written.
 */
@UntrackedTask(because = "writes lock files and managed tests in the project")
public abstract class TestotterLockTask extends TestotterEngineTask {

  /** Creates the task; Gradle instantiates it. */
  public TestotterLockTask() {
    // Properties are set from the command line.
  }

  /**
   * The spec file, relative to the project directory.
   *
   * @return the path
   */
  @Internal
  @Option(option = "spec", description = "The specification file, inside the project.")
  public abstract Property<String> getSpec();

  /**
   * The clause to lock; every clause of the spec when unset.
   *
   * @return the clause ID
   */
  @Internal
  @Option(option = "clause", description = "Only this clause (default: every clause of the spec).")
  public abstract Property<String> getClause();

  /** Locks the spec or clause. */
  @TaskAction
  public void lock() {
    final LockOptions options = options();
    final LockResult result = run(engine -> engine.lock(options));
    final String text = text(result);
    if (result.failed()) {
      throw new TestotterVerificationException(text);
    }
    getLogger().lifecycle(text);
  }

  private LockOptions options() {
    if (!getSpec().isPresent()) {
      throw new InvalidUserDataException(
          "testotterLock needs --spec=<path>, for example --spec=specs/refund.md");
    }
    final Path dir = ProjectPaths.canonical(getProjectDir().get().getAsFile().toPath());
    final Path spec = ProjectPaths.canonical(dir.resolve(getSpec().get()));
    if (!spec.startsWith(dir)) {
      throw new InvalidUserDataException(
          "--spec " + getSpec().get() + " is outside the project directory");
    }
    try {
      return new LockOptions(
          dir.relativize(spec).toString().replace('\\', '/'),
          Optional.ofNullable(getClause().getOrNull()).map(ClauseId::new));
    } catch (IllegalArgumentException e) {
      throw new InvalidUserDataException("--clause: " + e.getMessage(), e);
    }
  }

  /** One line per locked and refused clause, then the summary, like {@code testotter lock}. */
  static String text(final LockResult result) {
    final StringBuilder text = new StringBuilder(128);
    result.locked().forEach(id -> text.append("locked ").append(id.value()).append('\n'));
    for (final LockRefusal refusal : result.refused()) {
      text.append("refused ")
          .append(refusal.clause().value())
          .append(": ")
          .append(refusal.reason())
          .append('\n');
    }
    return text.append("Testotter lock: ")
        .append(result.spec())
        .append(", ")
        .append(result.locked().size())
        .append(" locked, ")
        .append(result.refused().size())
        .append(" refused")
        .toString();
  }
}
