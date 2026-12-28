package io.github.testotter.generate.orchestrate;

import static io.github.testotter.generate.orchestrate.Answers.BOTH;
import static io.github.testotter.generate.orchestrate.Answers.SPEC;
import static io.github.testotter.generate.orchestrate.Answers.answerFor;
import static io.github.testotter.generate.orchestrate.Answers.classWith;
import static io.github.testotter.generate.orchestrate.Answers.okAnswer;
import static io.github.testotter.generate.orchestrate.Answers.source;
import static io.github.testotter.generate.orchestrate.Runs.generate;
import static io.github.testotter.generate.orchestrate.Runs.lock;
import static io.github.testotter.generate.orchestrate.Runs.managed;
import static io.github.testotter.generate.orchestrate.Runs.plan;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.generate.GenerateResult;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Pending clauses in TDD mode and after their marker is removed (plan T9.7, LLD §5.5). */
class PendingResolutionTest {

  private static final ClauseId SECOND = new ClauseId("REFUND-002");
  private static final String MARKER = "<!-- testotter:pending ticket=PAY-1 until=2027-01-31 -->";
  private static final String ANNOTATION =
      "@TestotterPending(ticket = \"PAY-1\", until = \"2027-01-31\")";

  /** REFUND-002's red test expects a refund after the window, which the service does not give. */
  private static final String SECOND_RED =
      source(
          "assertThat(service.refund(Orders.amount(\"10.00\"), 10))"
              + ".isEqualByComparingTo(\"10.00\");",
          "assertThat(service.refund(Orders.amount(\"10.00\"), 31))"
              + ".isEqualByComparingTo(\"10.00\");");

  @TempDir Path dir;

  /** The project after a TDD run that accepted a red test for the pending REFUND-002. */
  private LoopFixture red() {
    final LoopFixture fixture = new LoopFixture(dir);
    fixture.edit(SPEC, "- Then nothing is refunded", "- Then nothing is refunded\n" + MARKER);
    fixture.config.put("verify.pending.enabled", "true");
    fixture.script(BOTH, 1, okAnswer(SECOND_RED));
    generate(fixture, Answers.request(true, false));
    return fixture;
  }

  @Test
  void tddModeAnnotatesTheAcceptedRedTestFromTheSpec() {
    final LoopFixture fixture = red();

    assertThat(managed(fixture).orElseThrow())
        .contains("import io.github.testotter.junit.TestotterPending;")
        .contains(
            "  "
                + ANNOTATION
                + "\n  @Test\n  @TestotterClause(\"REFUND-002\")\n  void noRefundAfterTheWindow()");
    assertThat(plan(fixture).units()).isEmpty();
  }

  @Test
  void aRemovedMarkerWhoseTestNowPassesIsRelockedWithoutAnAgentCall() {
    final LoopFixture fixture = red();
    final String inputsHash = lock(fixture).orElseThrow().clauses().get(SECOND).inputsHash();
    fixture.edit(SPEC, "\n" + MARKER, "");
    fixture.edit(
        "src/main/java/com/acme/RefundService.java",
        "return ageDays <= windowDays ? amount : BigDecimal.ZERO;",
        "return ageDays <= windowDays + 1 ? amount : BigDecimal.ZERO;");
    ProjectFiles.compileMain(dir.resolve("build/main-classes"));
    final int calls = fixture.agents.requests.size();

    final GenerateResult result = generate(fixture);

    assertThat(result.clauses())
        .extracting(clause -> clause.clause() + " " + clause.detail().orElse(""))
        .containsExactly("REFUND-002 " + Preparation.RESOLVED);
    assertThat(fixture.agents.requests).hasSize(calls);
    assertThat(managed(fixture).orElseThrow()).doesNotContain("TestotterPending");
    assertThat(lock(fixture).orElseThrow().clauses().get(SECOND).inputsHash())
        .isNotEqualTo(inputsHash);
    assertThat(plan(fixture).units()).isEmpty();
  }

  @Test
  void aRemovedMarkerWhoseTestStillFailsGoesToTheAgent() {
    final LoopFixture fixture = red();
    fixture.edit(SPEC, "\n" + MARKER, "");
    fixture.script(
        "REFUND-002",
        1,
        answerFor(
            "REFUND-002",
            "noRefundAfterTheWindow",
            classWith(
                "private final RefundService service = new RefundService(30);",
                "@Test @TestotterClause(\"REFUND-002\") void noRefundAfterTheWindow() {"
                    + " assertThat(service.refund(Orders.amount(\"5.00\"), 40))"
                    + ".isEqualByComparingTo(BigDecimal.ZERO); }")));

    final GenerateResult result = generate(fixture);

    assertThat(result.clauses())
        .extracting(clause -> clause.clause() + " " + clause.status())
        .containsExactly("REFUND-002 ACCEPTED");
    assertThat(result.clauses().get(0).detail()).isEmpty();
    assertThat(managed(fixture).orElseThrow()).doesNotContain("TestotterPending");
    assertThat(plan(fixture).units()).isEmpty();
  }
}
