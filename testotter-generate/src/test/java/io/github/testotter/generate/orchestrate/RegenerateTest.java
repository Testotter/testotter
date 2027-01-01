package io.github.testotter.generate.orchestrate;

import static io.github.testotter.generate.orchestrate.Answers.BOTH;
import static io.github.testotter.generate.orchestrate.Answers.GOOD;
import static io.github.testotter.generate.orchestrate.Answers.SPEC;
import static io.github.testotter.generate.orchestrate.Answers.answerFor;
import static io.github.testotter.generate.orchestrate.Answers.classWith;
import static io.github.testotter.generate.orchestrate.Answers.okAnswer;
import static io.github.testotter.generate.orchestrate.Runs.generate;
import static io.github.testotter.generate.orchestrate.Runs.lock;
import static io.github.testotter.generate.orchestrate.Runs.managed;
import static io.github.testotter.generate.orchestrate.Runs.plan;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.generate.Generator;
import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import io.github.testotter.spi.generate.GenerateResult;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Generating into an existing managed class (plan T9.7, LLD §10.6, §12.5). */
class RegenerateTest {

  private static final ClauseId FIRST = new ClauseId("REFUND-001");
  private static final ClauseId SECOND = new ClauseId("REFUND-002");

  /** REFUND-002 with another, still correct, assertion and REFUND-001 in another layout. */
  private static final String NEW_SECOND =
      classWith(
          "private final RefundService service = new RefundService(30);",
          "@Test @TestotterClause(\"REFUND-001\") void fullRefundInsideTheWindow() {"
              + " assertThat(1).isOne(); }",
          "@Test @TestotterClause(\"REFUND-002\") void noRefundAfterTheWindow() {"
              + " assertThat(service.refund(Orders.amount(\"5.00\"), 40))"
              + ".isEqualByComparingTo(BigDecimal.ZERO); }");

  @TempDir Path dir;

  /** The project after a first run that accepted both clauses. */
  private LoopFixture generated() {
    final LoopFixture fixture = new LoopFixture(dir).script(BOTH, 1, okAnswer(GOOD));
    assertThat(generate(fixture).clauses())
        .extracting(ClauseResult::status)
        .containsOnly(ClauseStatus.ACCEPTED);
    return fixture;
  }

  @Test
  void regeneratingOneClauseLeavesTheOtherMethodsByteIdentical() {
    final LoopFixture fixture = generated();
    final LockEntry first = lock(fixture).orElseThrow().clauses().get(FIRST);
    final String before = managed(fixture).orElseThrow();
    fixture.edit(SPEC, "- Then nothing is refunded", "- Then nothing at all is refunded");
    fixture.script("REFUND-002", 1, answerFor("REFUND-002", "noRefundAfterTheWindow", NEW_SECOND));

    final GenerateResult result = generate(fixture);

    assertThat(result.clauses())
        .as(fixture.read("build/testotter/generate/report.md"))
        .extracting(clause -> clause.clause() + " " + clause.status())
        .containsExactly("REFUND-002 ACCEPTED");
    final String after = managed(fixture).orElseThrow();
    final String firstMethod =
        before.substring(0, before.indexOf("  @Test\n  @TestotterClause(\"REFUND-002\")"));
    assertThat(after).startsWith(firstMethod).contains("Orders.amount(\"5.00\"), 40)");
    final LockFile lock = lock(fixture).orElseThrow();
    assertThat(lock.clauses().get(FIRST)).isEqualTo(first);
    assertThat(lock.clauses().get(SECOND).testHash()).isNotEqualTo(first.testHash());
    assertThat(plan(fixture).units()).isEmpty();
  }

  @Test
  void aFixtureChangeUpdatesTheFixtureHashAndRunsEveryClause() {
    final LoopFixture fixture = generated();
    final String fixtureHash = lock(fixture).orElseThrow().fixtureHash();
    fixture.edit(SPEC, "- Then nothing is refunded", "- Then nothing at all is refunded");
    final RecordingRuns runs = RecordingRuns.wrap(fixture);
    fixture.script(
        "REFUND-002",
        1,
        answerFor(
            "REFUND-002",
            "noRefundAfterTheWindow",
            NEW_SECOND.replace("new RefundService(30)", "new RefundService(29 + 1)")));

    final GenerateResult result = generate(fixture);

    assertThat(result.clauses())
        .extracting(ClauseResult::status)
        .containsOnly(ClauseStatus.ACCEPTED);
    assertThat(runs.ids())
        .containsExactlyInAnyOrder(
            Answers.TEST_CLASS + "#noRefundAfterTheWindow",
            Answers.TEST_CLASS + "#fullRefundInsideTheWindow");
    assertThat(managed(fixture).orElseThrow()).contains("new RefundService(29 + 1)");
    assertThat(lock(fixture).orElseThrow().fixtureHash()).isNotEqualTo(fixtureHash);
    assertThat(result.report().json()).contains("\"fixtureChanged\" : true");
    assertThat(fixture.read("build/testotter/generate/report.md"))
        .contains("The agent changed the fixture code of the class.");
  }

  @Test
  void aRenameIsMigratedWithoutAnAgentCall() {
    final LoopFixture fixture = generated();
    final int calls = fixture.agents.requests.size();
    fixture.edit(
        SPEC,
        "## REFUND-002 No refund after the window\n",
        "## REFUND-003 No refund after the window\n<!-- testotter:renamed-from REFUND-002 -->\n");

    final GenerateResult result = generate(fixture);

    assertThat(result.clauses())
        .extracting(clause -> clause.clause() + " " + clause.detail().orElse(""))
        .containsExactly("REFUND-003 renamed from REFUND-002");
    assertThat(fixture.agents.requests).hasSize(calls);
    assertThat(managed(fixture).orElseThrow()).contains("@TestotterClause(\"REFUND-003\")");
    final LockFile lock = lock(fixture).orElseThrow();
    assertThat(lock.clauses()).containsOnlyKeys(FIRST, new ClauseId("REFUND-003"));
    assertThat(lock.clauses().get(new ClauseId("REFUND-003")).previousIds())
        .containsExactly(SECOND);
    assertThat(plan(fixture).units()).isEmpty();
  }

  @Test
  void removedClausesLoseTheirMethodAndTheLastOneTheFileAndLock() {
    final LoopFixture fixture = generated();
    fixture.edit(
        SPEC,
        """
        ## REFUND-002 No refund after the window
        - Given an order paid 31 days ago
        - When a refund is requested
        - Then nothing is refunded
        """,
        "");

    generate(fixture);

    assertThat(managed(fixture).orElseThrow())
        .doesNotContain("REFUND-002")
        .contains("@TestotterClause(\"REFUND-001\")");
    assertThat(lock(fixture).orElseThrow().clauses()).containsOnlyKeys(FIRST);
    fixture.edit(
        SPEC,
        """
        ## REFUND-001 Full refund inside the window
        - Given an order paid 10 days ago
        - When a refund of the full amount is requested
        - Then the full amount is refunded
        """,
        "");

    generate(fixture);

    assertThat(managed(fixture)).isEmpty();
    assertThat(lock(fixture)).isEmpty();
  }

  @Test
  void anotherMethodNameIsFedBackToTheAgent() {
    final LoopFixture fixture = generated();
    fixture.edit(SPEC, "- Then nothing is refunded", "- Then nothing at all is refunded");
    fixture
        .script(
            "REFUND-002",
            1,
            answerFor(
                "REFUND-002",
                "fullRefundInsideTheWindow",
                classWith(
                    "private final RefundService service = new RefundService(30);",
                    "@Test @TestotterClause(\"REFUND-002\") void fullRefundInsideTheWindow() {"
                        + " assertThat(service.refund(Orders.amount(\"5.00\"), 40))"
                        + ".isEqualByComparingTo(BigDecimal.ZERO); }")))
        .script("REFUND-002", 2, answerFor("REFUND-002", "noRefundAfterTheWindow", NEW_SECOND));

    final GenerateResult result = generate(fixture);

    assertThat(result.clauses())
        .extracting(ClauseResult::status)
        .containsOnly(ClauseStatus.ACCEPTED);
    assertThat(fixture.agents.userPrompts().get(fixture.agents.userPrompts().size() - 1))
        .contains(
            "clauses[0].method: must be noRefundAfterTheWindow, not fullRefundInsideTheWindow");
  }

  @Test
  void aRenameWithAChangedClauseIsMigratedThenRegenerated() {
    final LoopFixture fixture = generated();
    fixture.edit(
        SPEC,
        "## REFUND-002 No refund after the window\n",
        "## REFUND-003 No refund after the window\n<!-- testotter:renamed-from REFUND-002 -->\n");
    fixture.edit(SPEC, "- Then nothing is refunded", "- Then nothing at all is refunded");
    fixture.script(
        "REFUND-003",
        1,
        answerFor(
            "REFUND-003",
            "noRefundAfterTheWindow",
            NEW_SECOND.replace("\"REFUND-002\"", "\"REFUND-003\"")));

    final GenerateResult result =
        new Generator(fixture.env()).generate(Answers.request(false, false));

    assertThat(result.clauses())
        .extracting(clause -> clause.clause() + " " + clause.status() + clause.detail().orElse(""))
        .containsExactly("REFUND-003 ACCEPTED");
    assertThat(lock(fixture).orElseThrow().clauses().get(new ClauseId("REFUND-003")).previousIds())
        .containsExactly(SECOND);
    assertThat(plan(fixture).units()).isEmpty();
  }
}
