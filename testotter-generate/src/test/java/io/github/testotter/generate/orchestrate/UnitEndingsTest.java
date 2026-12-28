package io.github.testotter.generate.orchestrate;

import static io.github.testotter.generate.orchestrate.Answers.BOTH;
import static io.github.testotter.generate.orchestrate.Answers.GOOD;
import static io.github.testotter.generate.orchestrate.Answers.okAnswer;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.generate.prompt.Question;
import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** How a unit ends without an accepted answer (plan T9.6, LLD §10.5). */
class UnitEndingsTest {

  @TempDir Path dir;

  private static List<ClauseStatus> statuses(final OrchestrationResult result) {
    return result.clauses().stream().map(ClauseResult::status).toList();
  }

  @Test
  void anAmbiguousAnswerRecordsTheQuestionsAndStops() {
    final LoopFixture fixture =
        new LoopFixture(dir)
            .script(
                BOTH,
                1,
                "{\"status\": \"ambiguous\", \"questions\": [{\"clause\": \"REFUND-002\","
                    + " \"question\": \"Is day 30 inside the window?\"}]}");

    final OrchestrationResult result = fixture.run();

    assertThat(statuses(result)).containsOnly(ClauseStatus.AMBIGUOUS);
    assertThat(result.clauses().get(0).detail())
        .contains("the agent asked about other clauses of the unit");
    assertThat(result.clauses().get(1).detail()).contains("Is day 30 inside the window?");
    assertThat(result.units().get(0).questions())
        .containsExactly(new Question(new ClauseId("REFUND-002"), "Is day 30 inside the window?"));
    assertThat(result.units().get(0).accepted()).isEmpty();
    assertThat(fixture.gate.outcomes()).containsExactly("ambiguous");
  }

  @Test
  void anAgentThatCannotImplementFailsTheUnit() {
    final LoopFixture fixture =
        new LoopFixture(dir)
            .script(BOTH, 1, "{\"status\": \"cannot_implement\", \"notes\": \"no clock\"}");

    final OrchestrationResult result = fixture.run();

    assertThat(statuses(result)).containsOnly(ClauseStatus.FAILED);
    assertThat(result.clauses().get(0).detail())
        .contains("the agent cannot implement it: no clock");
    assertThat(fixture.gate.outcomes()).containsExactly("failed");
  }

  @Test
  void aFailedAgentCallFailsTheUnitWithoutAnotherAttempt() {
    final LoopFixture fixture = new LoopFixture(dir);

    final OrchestrationResult result = fixture.run();

    assertThat(statuses(result)).containsOnly(ClauseStatus.FAILED);
    assertThat(result.clauses().get(0).detail().orElseThrow())
        .startsWith("agent call failed: no scripted response: expected the file ");
    assertThat(fixture.gate.outcomes()).containsExactly("failed");
    assertThat(fixture.gate.records.get(0).usage()).isEqualTo(Usage.ZERO);
  }

  @Test
  void validationCompilesIntoTheOutputDirectoryAndWritesNoSource() {
    final LoopFixture fixture = new LoopFixture(dir).script(BOTH, 1, okAnswer(GOOD));

    fixture.run();

    assertThat(dir.resolve("build/testotter/generate/classes/com/acme/RefundSpecTest.class"))
        .exists();
    assertThat(ProjectFiles.isEmpty(dir.resolve("src/testotterTest/java/com/acme"))).isTrue();
  }
}
