package io.github.testotter.generate.orchestrate;

import static io.github.testotter.generate.orchestrate.Answers.BOTH;
import static io.github.testotter.generate.orchestrate.Answers.GOOD;
import static io.github.testotter.generate.orchestrate.Answers.TEST_CLASS;
import static io.github.testotter.generate.orchestrate.Answers.okAnswer;
import static io.github.testotter.generate.orchestrate.Answers.source;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import io.github.testotter.spi.lang.TestStatus;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Scripted scenarios of the validation loop (plan T9.6, LLD §10.5). */
class ValidationLoopTest {

  /** A class whose first test calls {@code Thread.sleep}, which G004 rejects. */
  private static final String SLEEPS =
      source(
              "assertThat(service.refund(Orders.amount(\"1\"), 1)).isNotNull(); sleep();",
              "assertThat(service.refund(Orders.amount(\"10.00\"), 31))"
                  + ".isEqualByComparingTo(BigDecimal.ZERO);")
          .replace(
              "class RefundSpecTest {",
              "class RefundSpecTest {\n  private static void sleep()"
                  + " {\n    try {\n      Thread.sleep(1);\n    } catch (InterruptedException e) {\n"
                  + "      throw new IllegalStateException(e);\n    }\n  }\n");

  /** A class that does not compile: the subject has no method {@code refundAll}. */
  private static final String DOES_NOT_COMPILE =
      source(
          "assertThat(service.refundAll(Orders.amount(\"10.00\"))).isNotNull();",
          "assertThat(service.refund(Orders.amount(\"10.00\"), 31))"
              + ".isEqualByComparingTo(BigDecimal.ZERO);");

  /** A class whose second test fails: nothing is refunded after the window. */
  private static final String FAILS =
      source(
          "assertThat(service.refund(Orders.amount(\"10.00\"), 10))"
              + ".isEqualByComparingTo(\"10.00\");",
          "assertThat(service.refund(Orders.amount(\"10.00\"), 31))"
              + ".isEqualByComparingTo(\"10.00\");");

  @TempDir Path dir;

  private static String lines(final String... lines) {
    return String.join("\n", lines);
  }

  private static List<ClauseStatus> statuses(final OrchestrationResult result) {
    return result.clauses().stream().map(ClauseResult::status).toList();
  }

  @Test
  void aGoodFirstAnswerIsAccepted() {
    final LoopFixture fixture = new LoopFixture(dir).script(BOTH, 1, okAnswer(GOOD));

    final OrchestrationResult result = fixture.run();

    assertThat(statuses(result)).containsExactly(ClauseStatus.ACCEPTED, ClauseStatus.ACCEPTED);
    final UnitOutcome unit = result.units().get(0);
    assertThat(unit.attempts()).isEqualTo(1);
    final AcceptedUnit accepted = unit.accepted().orElseThrow();
    assertThat(accepted.file().file())
        .isEqualTo(Path.of("src/testotterTest/java/com/acme/RefundSpecTest.java"));
    assertThat(accepted.file().source()).contains(GOOD);
    assertThat(accepted.file().tests())
        .containsEntry(new ClauseId("REFUND-001"), TEST_CLASS + "#fullRefundInsideTheWindow");
    assertThat(accepted.modelId()).isEqualTo("scripted-model");
    assertThat(accepted.adapterId()).isEqualTo("scripted");
    assertThat(accepted.templateId()).isEqualTo("junit-unit@1");
    assertThat(accepted.ran()).isTrue();
    assertThat(accepted.outcomes())
        .extracting(o -> o.status())
        .containsExactly(TestStatus.PASSED, TestStatus.PASSED);
    assertThat(result.usage()).isEqualTo(new Usage(100, 50, new BigDecimal("0.01")));
    assertThat(unit.timings().agent()).isEqualTo(Duration.ofMillis(1));
    assertThat(fixture.gate.outcomes()).containsExactly("accepted");
    final RecordingGate.Entry entry = fixture.gate.records.get(0);
    assertThat(entry.clauseIds()).containsExactly("REFUND-001", "REFUND-002");
    assertThat(entry.modelId()).isEqualTo("scripted-model");
    assertThat(entry.call().operation()).isEqualTo("generate");
    assertThat(entry.call().adapterId()).isEqualTo("scripted");
    assertThat(entry.call().contextFiles())
        .containsExactly(
            "src/main/java/com/acme/RefundService.java",
            "src/testotterSupport/java/com/acme/support/Orders.java");
    assertThat(fixture.agents.requests.get(0).metadata())
        .containsEntry("clauseIds", "REFUND-001,REFUND-002")
        .containsEntry("attempt", "1");
    assertThat(fixture.agents.requests.get(0).workDir()).isEqualTo(dir);
    assertThat(dir.resolve(accepted.file().file())).doesNotExist();
  }

  @Test
  void aGuardrailViolationIsFedBackAndTheFixIsAccepted() {
    final LoopFixture fixture =
        new LoopFixture(dir).script(BOTH, 1, okAnswer(SLEEPS)).script(BOTH, 2, okAnswer(GOOD));

    final OrchestrationResult result = fixture.run();

    assertThat(statuses(result)).containsOnly(ClauseStatus.ACCEPTED);
    assertThat(result.units().get(0).attempts()).isEqualTo(2);
    assertThat(fixture.gate.outcomes()).containsExactly("retry", "accepted");
    assertThat(fixture.agents.userPrompts().get(0)).doesNotContain("# Feedback");
    assertThat(fixture.agents.userPrompts().get(1))
        .contains("# Feedback on your previous answer")
        .contains("1. G004 (line ");
  }

  @Test
  void aCompileErrorIsFedBackAndTheFixIsAccepted() {
    final LoopFixture fixture =
        new LoopFixture(dir)
            .script(BOTH, 1, okAnswer(DOES_NOT_COMPILE))
            .script(BOTH, 2, okAnswer(GOOD));

    final OrchestrationResult result = fixture.run();

    assertThat(statuses(result)).containsOnly(ClauseStatus.ACCEPTED);
    assertThat(fixture.agents.userPrompts().get(1))
        .contains("compile error src/testotterTest/java/com/acme/RefundSpecTest.java:")
        .contains("refundAll");
  }

  @Test
  void threeFailuresFailTheUnitWithTheLastFeedback() {
    final LoopFixture fixture =
        new LoopFixture(dir)
            .script(BOTH, 1, okAnswer(FAILS))
            .script(BOTH, 2, "\"not json\"")
            .script(BOTH, 3, okAnswer(FAILS));

    final OrchestrationResult result = fixture.run();

    assertThat(statuses(result)).containsOnly(ClauseStatus.FAILED);
    final UnitOutcome unit = result.units().get(0);
    assertThat(unit.attempts()).isEqualTo(3);
    assertThat(unit.accepted()).isEmpty();
    assertThat(unit.feedback())
        .singleElement()
        .asString()
        .startsWith("com.acme.RefundSpecTest#noRefundAfterTheWindow FAILED: ");
    assertThat(result.clauses().get(0).detail().orElseThrow())
        .startsWith("failed after 3 attempt(s): com.acme.RefundSpecTest#noRefundAfterTheWindow");
    assertThat(fixture.gate.outcomes()).containsExactly("retry", "retry", "failed");
    assertThat(fixture.agents.userPrompts().get(2)).contains("answer: not a single JSON object");
  }

  @Test
  void aHangingTestFailsAtTheConfiguredTimeout() {
    final String hangs =
        source(
                "assertThat(spin()).isTrue();",
                "assertThat(service.refund(Orders.amount(\"10.00\"), 31))"
                    + ".isEqualByComparingTo(BigDecimal.ZERO);")
            .replace(
                "class RefundSpecTest {",
                lines(
                    "class RefundSpecTest {",
                    "  private static boolean spin() {",
                    "    long n = 0;",
                    "    while (n >= 0) {",
                    "      n = n + 1 - 1;",
                    "    }",
                    "    return true;",
                    "  }"));
    final LoopFixture fixture =
        new LoopFixture(dir).script(BOTH, 1, okAnswer(hangs)).script(BOTH, 2, okAnswer(GOOD));
    fixture.config.put("generate.maxTimeoutSeconds", "1");

    final OrchestrationResult result = fixture.run();

    assertThat(statuses(result)).containsOnly(ClauseStatus.ACCEPTED);
    assertThat(fixture.agents.userPrompts().get(1))
        .contains("com.acme.RefundSpecTest#fullRefundInsideTheWindow FAILED")
        .contains("timed out after 1000 milliseconds");
  }
}
