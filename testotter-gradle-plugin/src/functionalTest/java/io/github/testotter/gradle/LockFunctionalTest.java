package io.github.testotter.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code testotterLock} on the {@code refunds} fixture (plan T7.5). */
class LockFunctionalTest {

  private static final String LOCK = "testotter/locks/specs/refund.md.lock.json";
  private static final String TEST = "src/testotterTest/java/com/acme/RefundSpecTest.java";
  private static final String SPEC = "--spec=specs/refund.md";

  @TempDir Path dir;

  private Path refunds() {
    return FunctionalProjects.fixture(
        "refunds", dir, "plugins {\n    id(\"io.github.testotter\")\n}\n");
  }

  private static void replace(
      final Path project, final String file, final String target, final String replacement) {
    final Path path = project.resolve(file);
    final String text = FunctionalProjects.read(path);
    assertThat(text).contains(target);
    FunctionalProjects.write(path, text.replace(target, replacement));
  }

  private static BuildResult verifyFails(final Path project) {
    return FunctionalProjects.runner(project, "testotterVerify").buildAndFail();
  }

  @Test
  void aHandWrittenManagedTestIsLockedAndAnEditFailsAgain() throws IOException {
    final Path project = refunds();
    Files.delete(project.resolve(LOCK));

    final BuildResult unlocked = verifyFails(project);
    final BuildResult locked = FunctionalProjects.runner(project, "testotterLock", SPEC).build();
    FunctionalProjects.runner(project, "testotterVerify").build();
    replace(project, TEST, "(\"10.00\"), 10)", "(\"10.00\"), 9)");
    final BuildResult edited = verifyFails(project);

    assertThat(unlocked.getOutput()).contains("TEST_EDITED").contains("Testotter: 2 problems");
    assertThat(locked.getOutput())
        .contains("locked REFUND-001\nlocked REFUND-002\n")
        .contains("Testotter lock: specs/refund.md, 2 locked, 0 refused");
    assertThat(FunctionalProjects.read(project.resolve(LOCK))).contains("\"agent\": \"manual\"");
    assertThat(edited.getOutput())
        .contains("TEST_EDITED      RefundSpecTest#fullRefundInsideTheWindow (REFUND-001)");
  }

  @Test
  void aRenamedClauseIsMigrated() {
    final Path project = refunds();
    replace(
        project,
        "specs/refund.md",
        "## REFUND-001 Full refund inside the window\n",
        "## REFUND-010 Full refund inside the window\n<!-- testotter:renamed-from REFUND-001 -->\n");

    final BuildResult pending = verifyFails(project);
    FunctionalProjects.runner(project, "testotterLock", SPEC, "--clause=REFUND-010").build();
    final BuildResult synced = FunctionalProjects.runner(project, "testotterVerify").build();

    assertThat(pending.getOutput()).contains("RENAME_PENDING");
    assertThat(synced.task(":testotterVerify").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(FunctionalProjects.read(project.resolve(LOCK)))
        .contains("\"REFUND-010\": {")
        .contains("\"previousIds\": [\"REFUND-001\"]")
        .doesNotContain("\"REFUND-001\": {");
    assertThat(FunctionalProjects.read(project.resolve(TEST)))
        .contains("@TestotterClause(\"REFUND-010\")");
  }

  @Test
  void aRefusedClauseFailsTheTask() {
    final Path project = refunds();

    final BuildResult result =
        FunctionalProjects.runner(project, "testotterLock", SPEC, "--clause=REFUND-002").build();
    replace(project, TEST, "@TestotterClause(\"REFUND-002\")", "@TestotterClause(\"REFUND-001\")");
    final BuildResult refused =
        FunctionalProjects.runner(project, "testotterLock", SPEC).buildAndFail();

    assertThat(result.getOutput()).contains("Testotter lock: specs/refund.md, 1 locked, 0 refused");
    assertThat(refused.getOutput())
        .contains("refused REFUND-001: several managed tests claim the clause")
        .contains("refused REFUND-002: no managed test claims the clause");
  }
}
