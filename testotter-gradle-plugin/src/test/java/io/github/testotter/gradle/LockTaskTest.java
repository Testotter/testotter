package io.github.testotter.gradle;

import static io.github.testotter.gradle.PluginFixtures.read;
import static io.github.testotter.gradle.PluginFixtures.refunds;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.gradle.api.InvalidUserDataException;
import org.gradle.api.Project;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code testotterLock} (LLD §11.1, §12.5, §16.4). */
class LockTaskTest {

  @TempDir Path dir;

  @BeforeEach
  void realPath() {
    dir = PluginFixtures.real(dir);
  }

  private static TestotterLockTask lock(final Project project) {
    return (TestotterLockTask) project.getTasks().getByName(TestotterCheckTasks.LOCK_TASK);
  }

  @Test
  void locksTheClauseOfTheOptions() {
    final TestotterLockTask task = lock(refunds(dir));
    task.getSpec().set("./specs/../specs/refund.md");
    task.getClause().set("REFUND-001");

    task.lock();

    assertThat(read(dir.resolve("testotter/locks/specs/refund.md.lock.json")))
        .contains("\"agent\": \"manual\"");
    assertThat(task.getGroup()).isEqualTo("verification");
  }

  @Test
  void aRefusedClauseFailsWithTheReport() {
    final TestotterLockTask task = lock(refunds(dir));
    task.getSpec().set("specs/refund.md");
    final Path test = dir.resolve("src/testotterTest/java/com/acme/RefundSpecTest.java");
    PluginFixtures.write(
        test,
        read(test).replace("@TestotterClause(\"REFUND-002\")", "@TestotterClause(\"REFUND-001\")"));

    assertThatThrownBy(task::lock)
        .isInstanceOf(TestotterVerificationException.class)
        .hasMessageEndingWith("Testotter lock: specs/refund.md, 0 locked, 2 refused");
  }

  @Test
  void theOptionsAreChecked() {
    final TestotterLockTask task = lock(refunds(dir));

    assertThatThrownBy(task::lock)
        .isInstanceOf(InvalidUserDataException.class)
        .hasMessage("testotterLock needs --spec=<path>, for example --spec=specs/refund.md");
    task.getSpec().set("../other/spec.md");
    assertThatThrownBy(task::lock)
        .isInstanceOf(InvalidUserDataException.class)
        .hasMessage("--spec ../other/spec.md is outside the project directory");
    task.getSpec().set("specs/refund.md");
    task.getClause().set("refund-1");
    assertThatThrownBy(task::lock)
        .isInstanceOf(InvalidUserDataException.class)
        .hasMessageStartingWith("--clause: invalid clause ID 'refund-1'");
  }
}
