package io.github.testotter.engine;

import static io.github.testotter.engine.LockOperationTest.LOCK;
import static io.github.testotter.engine.LockOperationTest.SPEC;
import static io.github.testotter.engine.LockOperationTest.TEST;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.TestotterException;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Clauses {@link TestotterEngine#lock} refuses: nothing is written. */
class LockRefusalTest {

  private static final ClauseId FIRST = new ClauseId("REFUND-001");

  @TempDir Path tempDir;

  @Test
  void twoTestsClaimingTheClauseAreRefused() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.replace(
        TEST,
        "    @Test\n    @TestotterClause(\"REFUND-002\")",
        "    @Test\n    @TestotterClause(\"REFUND-001\")\n    void again() {}\n\n"
            + "    @Test\n    @TestotterClause(\"REFUND-002\")");

    final LockResult result = refuse(fixture, Optional.of(FIRST));

    assertThat(result.refused())
        .containsExactly(
            new LockRefusal(
                FIRST,
                "several managed tests claim the clause:"
                    + " com.acme.RefundSpecTest#fullRefundInsideTheWindow,"
                    + " com.acme.RefundSpecTest#again"));
  }

  @Test
  void aRenamedClauseWhoseTestIsGoneIsRefused() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.replace(
        SPEC,
        "## REFUND-001 Full refund inside the window\n",
        "## REFUND-010 Full refund inside the window\n<!-- testotter:renamed-from REFUND-001 -->\n");
    fixture.replace(TEST, "void fullRefundInsideTheWindow()", "void fullRefundRenamedByHand()");
    assertThat(LockOperationTest.states(fixture)).contains(VerifyState.RENAME_PENDING);

    final LockResult result = refuse(fixture, Optional.empty());

    assertThat(result.refused())
        .containsExactly(
            new LockRefusal(
                new ClauseId("REFUND-010"), "the test of the renamed clause REFUND-001 is gone"));
  }

  @Test
  void aTestOutsideTheLockedTestClassIsRefused() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.replace(
        LOCK, "\"testClass\": \"com.acme.RefundSpecTest\"", "\"testClass\": \"com.acme.Gone\"");

    final LockResult result = refuse(fixture, Optional.of(FIRST));

    assertThat(result.refused())
        .containsExactly(
            new LockRefusal(
                FIRST,
                "test com.acme.RefundSpecTest#fullRefundInsideTheWindow is not in the spec's"
                    + " test class com.acme.Gone"));
  }

  @Test
  void unknownSpecsAndClausesAreErrors() {
    final EngineFixture fixture = new EngineFixture(tempDir);

    assertThatThrownBy(
            () -> fixture.engine().lock(new LockOptions("specs/none.md", Optional.empty())))
        .isInstanceOfSatisfying(
            TestotterException.class,
            e -> {
              assertThat(e.code()).isEqualTo("TOE-702");
              assertThat(e.getMessage()).contains("no spec specs/none.md");
            });
    assertThatThrownBy(() ->
            fixture.engine().lock(new LockOptions(SPEC, Optional.of(new ClauseId("REFUND-003")))))
        .hasMessageContaining("spec specs/refund.md has no clause REFUND-003");
  }

  @Test
  void aSpecThatCannotBeParsedIsAnError() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.write("specs/broken.md", "---\ntestotter: [\n---\n");

    assertThatThrownBy(
            () -> fixture.engine().lock(new LockOptions("specs/broken.md", Optional.empty())))
        .hasMessageContaining("spec specs/broken.md cannot be parsed; run lint");
  }

  private static LockResult refuse(final EngineFixture fixture, final Optional<ClauseId> clause) {
    final String before = fixture.read(LOCK);
    final LockResult result = fixture.engine().lock(new LockOptions(SPEC, clause));
    assertThat(result.failed()).isTrue();
    assertThat(result.locked()).isEmpty();
    assertThat(fixture.read(LOCK)).isEqualTo(before);
    return result;
  }
}
