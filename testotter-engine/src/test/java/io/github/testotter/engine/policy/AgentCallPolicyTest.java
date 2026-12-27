package io.github.testotter.engine.policy;

import static io.github.testotter.engine.policy.PolicyFixtures.CONTEXT;
import static io.github.testotter.engine.policy.PolicyFixtures.DENIED_MODEL;
import static io.github.testotter.engine.policy.PolicyFixtures.NOW;
import static io.github.testotter.engine.policy.PolicyFixtures.PROMPT;
import static io.github.testotter.engine.policy.PolicyFixtures.REASON;
import static io.github.testotter.engine.policy.PolicyFixtures.call;
import static io.github.testotter.engine.policy.PolicyFixtures.chain;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.engine.audit.AuditLog;
import io.github.testotter.engine.audit.FileAuditSink;
import io.github.testotter.engine.credentials.EnvCredentialProvider;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.audit.AuditRecord;
import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.policy.AgentCallView;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link PolicyChain#checkAgentCall} (LLD §28.1). */
class AgentCallPolicyTest {

  private static final String SECRET = "sk-ant-secret-value";

  @TempDir Path outputDir;

  private final List<AuditRecord> recorded = new ArrayList<>();
  private final List<String> asked = new ArrayList<>();

  @Test
  void anEnforcerDenyingAModelStopsTheAgentCall() {
    final PolicyChain chain =
        chain(List.of(new PolicyFixtures.DenyModel("org-policy", asked)), recorded);

    assertThatThrownBy(() -> chain.checkAgentCall(call(DENIED_MODEL), List.of("refund.full"), 1))
        .isInstanceOfSatisfying(
            TestotterException.class,
            e -> {
              assertThat(e.code()).isEqualTo("TOE-401");
              assertThat(e.getMessage())
                  .contains(
                      "policy org-policy denied the generate call to anthropic model "
                          + DENIED_MODEL
                          + ": "
                          + REASON);
              assertThat(e.hint()).contains("org-policy").contains("cannot be overridden");
            });
  }

  @Test
  void aDenialIsAudited() {
    final PolicyChain chain =
        chain(List.of(new PolicyFixtures.DenyModel("org-policy", asked)), recorded);

    assertThatThrownBy(() -> chain.checkAgentCall(call(DENIED_MODEL), List.of("refund.full"), 1))
        .isInstanceOf(TestotterException.class);

    assertThat(recorded)
        .containsExactly(
            new AuditRecord(
                NOW,
                "0.1.0",
                "generate",
                "ci-bot",
                "payments",
                List.of("refund.full"),
                "anthropic",
                DENIED_MODEL,
                List.of("src/main/java/com/example/Refund.java"),
                1,
                0,
                0,
                BigDecimal.ZERO,
                "denied",
                Optional.of(REASON)));
  }

  @Test
  void auditRecordsHoldNoCredentialsAndNoPromptBodies() throws IOException {
    final Credential credential =
        new EnvCredentialProvider(Map.of("ANTHROPIC_API_KEY", SECRET)::get)
            .resolve("anthropic.apiKey")
            .orElseThrow();
    final AgentCallView call =
        new AgentCallView(
            "generate",
            "anthropic",
            DENIED_MODEL,
            Map.of("model", DENIED_MODEL, "credential", credential.name()),
            List.of("src/main/java/com/example/Refund.java"),
            PROMPT.length());
    final PolicyChain chain =
        new PolicyChain(
            List.of(new PolicyFixtures.DenyModel("org-policy", asked)),
            new AuditLog(List.of(new FileAuditSink(outputDir)), Set.of(), message -> {}),
            CONTEXT);

    assertThatThrownBy(() -> chain.checkAgentCall(call, List.of("refund.full"), 0))
        .isInstanceOf(TestotterException.class);

    assertThat(Files.readString(outputDir.resolve(FileAuditSink.FILE), StandardCharsets.UTF_8))
        .contains("\"outcome\":\"denied\"")
        .doesNotContain(SECRET)
        .doesNotContain(PROMPT)
        .doesNotContain("credential");
  }

  @Test
  void allowedCallsAskEveryEnforcerAndAreNotAudited() {
    final PolicyChain chain =
        chain(
            List.of(
                new PolicyFixtures.DenyModel("first-policy", asked),
                new PolicyFixtures.DenyModel("second-policy", asked)),
            recorded);

    assertThatCode(() -> chain.checkAgentCall(call("claude-sonnet-5-6"), List.of(), 0))
        .doesNotThrowAnyException();

    assertThat(asked).containsExactly("first-policy:call", "second-policy:call");
    assertThat(recorded).isEmpty();
  }

  @Test
  void theFirstDenialStopsTheChain() {
    final PolicyChain chain =
        chain(
            List.of(
                new PolicyFixtures.DenyModel("first-policy", asked),
                new PolicyFixtures.DenyModel("second-policy", asked)),
            recorded);

    assertThatThrownBy(() -> chain.checkAgentCall(call(DENIED_MODEL), List.of(), 0))
        .hasMessageContaining("policy first-policy denied");
    assertThat(asked).containsExactly("first-policy:call");
    assertThat(recorded).hasSize(1);
  }
}
