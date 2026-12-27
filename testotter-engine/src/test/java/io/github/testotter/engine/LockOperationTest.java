package io.github.testotter.engine;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.lock.LockStore;
import io.github.testotter.core.verify.ClauseVerdict;
import io.github.testotter.core.verify.JudgedClause;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.ClauseId;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link TestotterEngine#lock} on the {@code refunds} fixture project. */
class LockOperationTest {

  static final String SPEC = "specs/refund.md";
  static final String LOCK = "testotter/locks/specs/refund.md.lock.json";
  static final String TEST = "src/testotterTest/java/com/acme/RefundSpecTest.java";
  private static final ClauseId FIRST = new ClauseId("REFUND-001");
  private static final ClauseId THIRD = new ClauseId("REFUND-003");
  private static final String NEW_CLAUSE =
      """

      ## REFUND-003 Partial refund
      - When a partial refund is requested
      - Then the partial amount is refunded
      """;

  @TempDir Path tempDir;

  @Test
  void anEditedTestIsAcceptedIntoTheLock() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.replace(TEST, "Orders.amount(\"10.00\"), 10)", "Orders.amount(\"10.00\"), 9)");
    assertThat(fixture.engine().verify(new VerifyOptions()).failed()).isTrue();

    final LockResult result = fixture.engine().lock(new LockOptions(SPEC, Optional.empty()));

    assertThat(result.failed()).isFalse();
    assertThat(result.locked()).containsExactly(FIRST, new ClauseId("REFUND-002"));
    assertThat(states(fixture)).containsOnly(VerifyState.IN_SYNC);
    final LockEntry entry = lock(fixture).clauses().get(FIRST);
    assertThat(entry.provenance().agent()).isEqualTo("manual");
    assertThat(entry.provenance().templateId()).isEmpty();
    assertThat(entry.provenance().model()).isEmpty();
    assertThat(entry.provenance().generatedAt()).isEqualTo(Instant.parse("2027-01-10T09:00:00Z"));
    assertThat(entry.provenance().testotterVersion()).isEqualTo(TestotterVersion.current());
    assertThat(entry.assertedThenSteps()).containsExactly(2);
    assertThat(entry.test()).isEqualTo("com.acme.RefundSpecTest#fullRefundInsideTheWindow");
  }

  @Test
  void editingALockedTestFailsAgain() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.engine().lock(new LockOptions(SPEC, Optional.empty()));

    fixture.replace(TEST, "Orders.amount(\"10.00\"), 10)", "Orders.amount(\"10.00\"), 8)");

    assertThat(states(fixture)).containsExactly(VerifyState.TEST_EDITED, VerifyState.IN_SYNC);
  }

  @Test
  void oneClauseLocksOnlyThatEntry() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    final LockEntry before = lock(fixture).clauses().get(new ClauseId("REFUND-002"));

    final LockResult result = fixture.engine().lock(new LockOptions(SPEC, Optional.of(FIRST)));

    assertThat(result.locked()).containsExactly(FIRST);
    assertThat(lock(fixture).clauses().get(FIRST).provenance().isManual()).isTrue();
    assertThat(lock(fixture).clauses().get(new ClauseId("REFUND-002"))).isEqualTo(before);
  }

  @Test
  void aClauseWithoutATestRefusesTheWholeLock() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.write(SPEC, fixture.read(SPEC) + NEW_CLAUSE);
    final String before = fixture.read(LOCK);

    final LockResult result = fixture.engine().lock(new LockOptions(SPEC, Optional.empty()));

    assertThat(result.failed()).isTrue();
    assertThat(result.locked()).isEmpty();
    assertThat(result.refused())
        .containsExactly(new LockRefusal(THIRD, "no managed test claims the clause"));
    assertThat(fixture.read(LOCK)).isEqualTo(before);
  }

  @Test
  void aNamedClauseWithoutATestIsRefused() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.write(SPEC, fixture.read(SPEC) + NEW_CLAUSE);

    final LockResult result = fixture.engine().lock(new LockOptions(SPEC, Optional.of(THIRD)));

    assertThat(result.refused()).extracting(LockRefusal::clause).containsExactly(THIRD);
  }

  @Test
  void aSpecWithoutLockGetsANewLockFile() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    deleteLock(fixture);

    final LockResult result = fixture.engine().lock(new LockOptions(SPEC, Optional.empty()));

    assertThat(result.failed()).isFalse();
    final LockFile lock = lock(fixture);
    assertThat(lock.testClass()).isEqualTo("com.acme.RefundSpecTest");
    assertThat(lock.fixtureHash()).startsWith("sha256:");
    assertThat(states(fixture)).containsOnly(VerifyState.IN_SYNC);
  }

  @Test
  void aSpecWithoutClausesLocksNothing() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.write(
        "specs/empty.md",
        "---\ntestotter: 1\nlevel: unit\nsubject: com.acme.RefundService\n---\n# Empty\n");

    final LockResult result =
        fixture.engine().lock(new LockOptions("specs/empty.md", Optional.empty()));

    assertThat(result.failed()).isFalse();
    assertThat(result.locked()).isEmpty();
    assertThat(fixture.exists("testotter/locks/specs/empty.md.lock.json")).isFalse();
  }

  static List<VerifyState> states(final EngineFixture fixture) {
    return fixture.engine().verify(new VerifyOptions()).report().clauses().stream()
        .map(JudgedClause::verdict)
        .map(ClauseVerdict::state)
        .toList();
  }

  static LockFile lock(final EngineFixture fixture) {
    return new LockStore(fixture.dir).read(SPEC).orElseThrow();
  }

  private static void deleteLock(final EngineFixture fixture) {
    try {
      Files.delete(fixture.dir.resolve(LOCK));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
