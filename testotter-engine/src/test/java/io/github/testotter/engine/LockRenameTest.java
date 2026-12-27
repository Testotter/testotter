package io.github.testotter.engine;

import static io.github.testotter.engine.LockOperationTest.SPEC;
import static io.github.testotter.engine.LockOperationTest.TEST;
import static io.github.testotter.engine.LockOperationTest.lock;
import static io.github.testotter.engine.LockOperationTest.states;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.ClauseId;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link TestotterEngine#lock} migrates clause renames (LLD §12.5). */
class LockRenameTest {

  private static final ClauseId OLD = new ClauseId("REFUND-001");
  private static final ClauseId NEW = new ClauseId("REFUND-010");
  private static final String HEADING = "## REFUND-001 Full refund inside the window\n";
  private static final String RENAMED =
      "## REFUND-010 Full refund inside the window\n<!-- testotter:renamed-from REFUND-001 -->\n";

  @TempDir Path tempDir;

  @Test
  void aRenamedClauseIsMigratedWithoutBecomingManual() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    final LockEntry before = lock(fixture).clauses().get(OLD);
    fixture.replace(SPEC, HEADING, RENAMED);
    assertThat(states(fixture)).containsExactly(VerifyState.RENAME_PENDING, VerifyState.IN_SYNC);

    final LockResult result = fixture.engine().lock(new LockOptions(SPEC, Optional.empty()));

    assertThat(result.locked()).containsExactly(NEW, new ClauseId("REFUND-002"));
    assertThat(states(fixture)).containsOnly(VerifyState.IN_SYNC);
    assertThat(fixture.read(TEST))
        .contains("@TestotterClause(\"REFUND-010\")")
        .contains("@DisplayName(\"REFUND-010 Full refund inside the window\")")
        .doesNotContain("REFUND-001");
    final LockEntry entry = lock(fixture).clauses().get(NEW);
    assertThat(lock(fixture).clauses()).doesNotContainKey(OLD);
    assertThat(entry.previousIds()).containsExactly(OLD);
    assertThat(entry.provenance()).isEqualTo(before.provenance());
    assertThat(entry.clauseHash()).isEqualTo(before.clauseHash());
    assertThat(entry.testHash()).isNotEqualTo(before.testHash());
  }

  @Test
  void aRenamedClauseWithChangedTextIsThenSpecChanged() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.replace(SPEC, HEADING, RENAMED);
    fixture.replace(SPEC, "Then the full amount is refunded", "Then all of it is refunded");

    fixture.engine().lock(new LockOptions(SPEC, Optional.of(NEW)));

    assertThat(states(fixture)).containsExactly(VerifyState.SPEC_CHANGED, VerifyState.IN_SYNC);
    assertThat(lock(fixture).clauses().get(NEW).previousIds()).containsExactly(OLD);
  }
}
