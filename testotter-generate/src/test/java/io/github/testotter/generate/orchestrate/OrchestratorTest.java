package io.github.testotter.generate.orchestrate;

import static io.github.testotter.generate.orchestrate.Answers.BOTH;
import static io.github.testotter.generate.orchestrate.Answers.GOOD;
import static io.github.testotter.generate.orchestrate.Answers.SPEC;
import static io.github.testotter.generate.orchestrate.Answers.okAnswer;
import static io.github.testotter.generate.orchestrate.Results.detail;
import static io.github.testotter.generate.orchestrate.Results.statuses;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.core.project.ProjectSnapshot;
import io.github.testotter.generate.context.TestPolicies;
import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.generate.plan.Plan;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import io.github.testotter.spi.generate.GenerateRequest;
import io.github.testotter.spi.policy.EffectiveConfigView;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The orchestrator around the loop: policy, dry run, agents, context, classes (T9.6). */
class OrchestratorTest {

  @TempDir Path dir;

  @Test
  void aPolicyDenialStopsTheRunBeforeTheAgentIsCalled() {
    final LoopFixture fixture = new LoopFixture(dir).script(BOTH, 1, okAnswer(GOOD));
    fixture.gate = new RecordingGate(Optional.of("model not allowed"));

    assertThatThrownBy(fixture::run)
        .isInstanceOf(TestotterException.class)
        .extracting(e -> ((TestotterException) e).code())
        .isEqualTo("TOE-401");
    assertThat(fixture.agents.requests).isEmpty();
    assertThat(fixture.gate.outcomes()).containsExactly("denied");
  }

  @Test
  void aDryRunMakesNoAgentCall() {
    final LoopFixture fixture = new LoopFixture(dir);
    fixture.config.remove("agent.generate.adapter");

    final OrchestrationResult result = fixture.run(Answers.request(false, true));

    assertThat(statuses(result)).containsOnly("REFUND-001 SKIPPED", "REFUND-002 SKIPPED");
    assertThat(detail(result, 0)).isEqualTo("dry run");
    assertThat(fixture.gate.checks).isEmpty();
  }

  @Test
  void generationNeedsAConfiguredAdapterOnTheClassPath() {
    final LoopFixture none = new LoopFixture(dir.resolve("none"));
    none.config.remove("agent.generate.adapter");
    final LoopFixture unknown = new LoopFixture(dir.resolve("unknown"));
    unknown.config.put("agent.generate.adapter", "missing");

    assertThatThrownBy(none::run)
        .hasMessage("no agent is configured for generation")
        .extracting(e -> ((TestotterException) e).code())
        .isEqualTo("TOE-904");
    assertThatThrownBy(unknown::run)
        .hasMessage("the agent adapter missing is not on the generation class path");
  }

  @Test
  void aBlockedContextMakesNoAgentCall() {
    final LoopFixture fixture = new LoopFixture(dir);
    fixture.policies.add(TestPolicies.blocking("classified", "restricted data"));

    final OrchestrationResult result = fixture.run();

    assertThat(statuses(result))
        .containsExactly("REFUND-001 BLOCKED_BY_POLICY", "REFUND-002 BLOCKED_BY_POLICY");
    assertThat(detail(result, 0)).isEqualTo("context policy classified: restricted data");
    assertThat(fixture.agents.requests).isEmpty();
  }

  @Test
  void anExistingClassWithAnotherNameIsNotRegenerated() {
    final LoopFixture fixture = new LoopFixture(dir);
    fixture.write(
        "src/testotterTest/java/com/acme/OldRefundTest.java",
        GOOD.replace("class RefundSpecTest", "class OldRefundTest"));

    final OrchestrationResult result =
        fixture.run(new GenerateRequest(List.of(), List.of(), true, false, false, false, false));

    final List<ClauseResult> units = result.units().get(0).results();
    assertThat(units).extracting(ClauseResult::status).containsOnly(ClauseStatus.SKIPPED);
    assertThat(units.get(0).detail())
        .contains(
            "the managed class com.acme.OldRefundTest does not match the planned test class"
                + " com.acme.RefundSpecTest; rename the class or change testClass in the spec");
    assertThat(fixture.agents.requests).isEmpty();
  }

  @Test
  void thePromptShowsTheSpecSteeringAndEachClauseItsNotes() {
    final LoopFixture fixture = new LoopFixture(dir).script(BOTH, 1, okAnswer(GOOD));
    fixture.edit(
        SPEC,
        "- Then the full amount is refunded",
        "- Then the full amount is refunded\n\n> impl: use a 30 day window");

    fixture.run();

    final String prompt = fixture.agents.userPrompts().get(0);
    assertThat(prompt).doesNotContain("REFUND-001 implementation notes");
    assertThat(prompt.substring(prompt.indexOf("# Clauses to implement")))
        .contains("use a 30 day window");
  }

  @Test
  void unitsWithoutTargetsNeedNoAgent() {
    final LoopFixture fixture = new LoopFixture(dir);
    fixture.config.remove("agent.generate.adapter");
    final Orchestrator orchestrator = new Orchestrator(fixture.env());
    final GenerationSettings settings =
        GenerationSettings.of(new EffectiveConfigView(fixture.config));
    final ProjectSnapshot snapshot = orchestrator.snapshot(settings);
    final GenerateRequest request = Answers.request(false, false);
    final GenerationUnit planned = orchestrator.plan(request, settings, snapshot).units().get(0);
    final GenerationUnit removalsOnly =
        new GenerationUnit(
            planned.specPath(), planned.spec(), List.of(), List.of(), List.of(), Optional.empty());

    final OrchestrationResult result =
        orchestrator.run(
            request, settings, snapshot, new Plan(List.of(removalsOnly), List.of()), unit -> {});

    assertThat(result.units())
        .singleElement()
        .satisfies(unit -> {
          assertThat(unit.results()).isEmpty();
          assertThat(unit.attempts()).isZero();
        });
    assertThat(result.usage()).isEqualTo(Usage.ZERO);
  }
}
