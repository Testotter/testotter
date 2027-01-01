package io.github.testotter.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.engine.fixtures.DenyCallsPolicy;
import io.github.testotter.engine.fixtures.DenyVerifyPolicy;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.generate.AgentCallOutcome;
import io.github.testotter.spi.generate.ClauseStatus;
import io.github.testotter.spi.generate.GenerateRequest;
import io.github.testotter.spi.generate.GenerationEnvironment;
import io.github.testotter.spi.policy.AgentCallView;
import io.github.testotter.spi.policy.PolicyEnforcer;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The {@code generate} operation (plan T9.8, LLD §25.2, §25.3). */
class GenerateOperationTest {

  private static final String CONFIG = "testotter: 1\n";

  @TempDir Path tempDir;

  private final RecordingGeneration service = new RecordingGeneration();

  private TestotterEngine engine(final EngineFixture fixture) {
    return fixture.engine(
        CONFIG,
        Map.of(),
        env ->
            env.withGenerationService(service)
                .withTestRuntimeClasspath(List.of(fixture.dir.resolve("runtime.jar"))));
  }

  private static GenerateOptions options(final boolean strict) {
    return new GenerateOptions(
        List.of("specs/refund.md"),
        List.of(new ClauseId("REFUND-001")),
        true,
        true,
        strict,
        true,
        true);
  }

  @Test
  void theServiceGetsTheRequestAndTheEnginePlumbing() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    service.answer(ClauseStatus.ACCEPTED, null);

    final GenerateResult result;
    try (TestotterEngine engine = engine(fixture)) {
      result = engine.generate(options(false));
    }

    assertThat(service.requests)
        .containsExactly(
            new GenerateRequest(
                List.of("specs/refund.md"),
                List.of(new ClauseId("REFUND-001")),
                true,
                true,
                false,
                true,
                true));
    final GenerationEnvironment env = service.environments.get(0);
    assertThat(env.layout().projectDir()).isEqualTo(fixture.dir);
    assertThat(env.layout().testRuntimeClasspath())
        .containsExactly(fixture.dir.resolve("runtime.jar"));
    assertThat(env.layout().outputDir())
        .isEqualTo(fixture.dir.resolve("build/testotter/generate/classes"));
    assertThat(env.language().id()).isEqualTo("java");
    assertThat(env.config().get("language")).contains("java");
    assertThat(env.credentials().resolve("TESTOTTER_NO_SUCH_VARIABLE")).isEmpty();
    assertThat(env.outputDir()).isEqualTo(fixture.dir.resolve("build/testotter"));
    assertThat(env.testotterVersion()).isEqualTo(TestotterVersion.current());
    assertThat(env.clock().instant()).isEqualTo(EngineFixture.NOW);
    assertThat(result.clauses()).isEqualTo(service.results);
    assertThat(result.usage()).isEqualTo(new Usage(150, 50, new BigDecimal("0.02")));
    assertThat(result.json()).isEqualTo(RecordingGeneration.JSON);
    assertThat(result.failed()).isFalse();
    assertThat(result.count(ClauseStatus.ACCEPTED)).isOne();
    assertThat(result.count(ClauseStatus.FAILED)).isZero();
    assertThat(fixture.read("build/testotter/generate/report.json"))
        .isEqualTo(RecordingGeneration.JSON);
  }

  @Test
  void withoutAGenerationServiceGenerationIsUnavailable() {
    final EngineFixture fixture = new EngineFixture(tempDir);

    try (TestotterEngine engine = fixture.engine()) {
      assertThatThrownBy(() -> engine.generate(options(false)))
          .isInstanceOfSatisfying(
              TestotterException.class,
              e -> {
                assertThat(e.code()).isEqualTo("TOE-905");
                assertThat(e.hint()).contains("EngineEnvironment.withGenerationService");
              });
    }
  }

  @Test
  void twoClausesWithTheSameMethodNameFailBeforeTheService() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.write(
        "specs/refund.md",
        fixture
            .read("specs/refund.md")
            .replace(
                "REFUND-002 No refund after the window",
                "REFUND-002 Full refund: inside the window"));

    try (TestotterEngine engine = engine(fixture)) {
      assertThatThrownBy(() -> engine.generate(options(false)))
          .isInstanceOfSatisfying(
              TestotterException.class,
              e -> {
                assertThat(e.code()).isEqualTo("TOE-909");
                assertThat(e.getMessage())
                    .isEqualTo(
                        "clauses REFUND-001 and REFUND-002 of specs/refund.md both give the test"
                            + " method name fullRefundInsideTheWindow");
                assertThat(e.hint()).contains("TOL016");
              });
    }
    assertThat(service.requests).isEmpty();
  }

  @Test
  void twoSpecsWithTheSameTestClassFailBeforeTheService() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.write("specs/copy.md", fixture.read("specs/refund.md").replace("REFUND-", "COPY-"));

    try (TestotterEngine engine = engine(fixture)) {
      assertThatThrownBy(() -> engine.generate(options(false)))
          .isInstanceOfSatisfying(
              TestotterException.class,
              e -> {
                assertThat(e.code()).isEqualTo("TOE-906");
                assertThat(e.getMessage())
                    .isEqualTo(
                        "specs specs/copy.md and specs/refund.md both generate the test class"
                            + " com.acme.RefundServiceSpecTest");
              });
    }
    assertThat(service.requests).isEmpty();
  }

  @Test
  void aDeniedConfigurationStopsGenerationBeforeTheService() {
    final EngineFixture fixture = new EngineFixture(tempDir);

    try (TestotterEngine engine =
        fixture.engine(
            CONFIG + "extensions:\n  enabled: [deny-java]\n",
            Map.of(PolicyEnforcer.class, List.of(DenyVerifyPolicy.class)),
            env -> env.withGenerationService(service))) {
      assertThatThrownBy(() -> engine.generate(options(false)))
          .isInstanceOfSatisfying(
              TestotterException.class,
              e ->
                  assertThat(e.getMessage())
                      .isEqualTo(
                          "policy deny-java denied the configuration for generate:"
                              + " java projects are not allowed here"));
    }
    assertThat(service.requests).isEmpty();
  }

  @Test
  void theGateChecksCallsWithThePoliciesAndAuditsThem() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    final AgentCallView call =
        new AgentCallView(
            "generate",
            "scripted",
            "scripted-model",
            Map.of(),
            List.of("src/main/java/com/acme/RefundService.java"),
            10);
    service.during =
        env -> {
          env.gate().check(call, List.of("REFUND-001"), 0);
          env.gate()
              .record(
                  call,
                  List.of("REFUND-001"),
                  2,
                  "scripted-model-2",
                  new Usage(100, 50, new BigDecimal("0.01")),
                  AgentCallOutcome.ACCEPTED);
        };

    try (TestotterEngine engine = engine(fixture)) {
      engine.generate(options(false));
    }

    assertThat(fixture.read("build/testotter/audit/audit.jsonl"))
        .isEqualTo(
            "{\"timestamp\":\"2027-01-10T09:00:00Z\",\"testotterVersion\":\""
                + TestotterVersion.current()
                + "\",\"operation\":\"generate\",\"user\":\""
                + System.getProperty("user.name", "unknown")
                + "\",\"projectId\":\"refunds\",\"clauseIds\":[\"REFUND-001\"],"
                + "\"adapterId\":\"scripted\",\"modelId\":\"scripted-model-2\","
                + "\"contextFiles\":[\"src/main/java/com/acme/RefundService.java\"],"
                + "\"redactions\":2,\"inputTokens\":100,\"outputTokens\":50,\"costUsd\":0.01,"
                + "\"outcome\":\"accepted\"}\n");
  }

  @Test
  void aDeniedCallIsBlockedByPolicy() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    service.during =
        env ->
            env.gate()
                .check(
                    new AgentCallView("generate", "scripted", "m", Map.of(), List.of(), 1),
                    List.of("REFUND-001"),
                    0);

    try (TestotterEngine engine =
        fixture.engine(
            CONFIG + "extensions:\n  enabled: [deny-calls]\n",
            Map.of(PolicyEnforcer.class, List.of(DenyCallsPolicy.class)),
            env -> env.withGenerationService(service))) {
      assertThatThrownBy(() -> engine.generate(options(false)))
          .isInstanceOfSatisfying(
              TestotterException.class, e -> assertThat(e.code()).isEqualTo("TOE-401"));
    }
    assertThat(fixture.read("build/testotter/audit/audit.jsonl"))
        .contains("\"outcome\":\"denied\",\"denialReason\":\"no agent calls\"");
    assertThat(fixture.exists("build/testotter/generate/report.json")).isFalse();
  }
}
