package io.github.testotter.engine.policy;

import static io.github.testotter.engine.policy.PolicyFixtures.CONTEXT;
import static io.github.testotter.engine.policy.PolicyFixtures.DENIED_MODEL;
import static io.github.testotter.engine.policy.PolicyFixtures.NOW;
import static io.github.testotter.engine.policy.PolicyFixtures.REASON;
import static io.github.testotter.engine.policy.PolicyFixtures.chain;
import static io.github.testotter.engine.policy.PolicyFixtures.config;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.engine.audit.AuditLog;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.audit.AuditRecord;
import io.github.testotter.spi.policy.EffectiveConfigView;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** {@link PolicyChain#checkConfig} (LLD §28.1). */
class ConfigPolicyTest {

  private final List<AuditRecord> recorded = new ArrayList<>();
  private final List<String> asked = new ArrayList<>();

  @Test
  void anAllowedConfigurationAsksEveryEnforcer() {
    final PolicyChain chain =
        chain(
            List.of(
                new PolicyFixtures.DenyModel("first-policy", asked),
                new PolicyFixtures.DenyModel("second-policy", asked)),
            recorded);

    assertThatCode(() -> chain.checkConfig("verify", config("claude-sonnet-5-6")))
        .doesNotThrowAnyException();

    assertThat(asked).containsExactly("first-policy:config", "second-policy:config");
    assertThat(recorded).isEmpty();
  }

  @Test
  void aDenialStopsTheOperationAndIsAudited() {
    final PolicyChain chain =
        chain(List.of(new PolicyFixtures.DenyModel("org-policy", asked)), recorded);

    assertThatThrownBy(() -> chain.checkConfig("verify", config(DENIED_MODEL)))
        .isInstanceOfSatisfying(
            TestotterException.class,
            e -> {
              assertThat(e.code()).isEqualTo("TOE-401");
              assertThat(e.getMessage())
                  .contains("policy org-policy denied the configuration for verify: " + REASON);
            });

    assertThat(recorded)
        .containsExactly(
            new AuditRecord(
                NOW,
                "0.1.0",
                "verify",
                "ci-bot",
                "payments",
                List.of(),
                "anthropic",
                DENIED_MODEL,
                List.of(),
                0,
                0,
                0,
                BigDecimal.ZERO,
                "denied",
                Optional.of(REASON)));
  }

  @Test
  void aConfigurationWithoutAgentIsAuditedWithEmptyIds() {
    final PolicyChain chain = chain(List.of(new PolicyFixtures.DenyAll("deny-all")), recorded);

    assertThatThrownBy(() -> chain.checkConfig("lint", new EffectiveConfigView(Map.of())))
        .isInstanceOf(TestotterException.class);

    assertThat(recorded)
        .singleElement()
        .satisfies(record -> {
          assertThat(record.adapterId()).isEmpty();
          assertThat(record.modelId()).isEmpty();
          assertThat(record.operation()).isEqualTo("lint");
        });
  }

  @Test
  void aFailingRequiredAuditSinkIsSuppressedByTheDenial() {
    final PolicyChain chain =
        new PolicyChain(
            List.of(new PolicyFixtures.DenyAll("deny-all")),
            new AuditLog(
                List.of(new PolicyFixtures.FailingSink("org-audit")),
                Set.of("org-audit"),
                message -> {}),
            CONTEXT);

    assertThatThrownBy(() -> chain.checkConfig("verify", new EffectiveConfigView(Map.of())))
        .isInstanceOfSatisfying(
            TestotterException.class,
            e -> {
              assertThat(e.code()).isEqualTo("TOE-401");
              assertThat(e.getSuppressed())
                  .singleElement()
                  .extracting(s -> ((TestotterException) s).code())
                  .isEqualTo("TOE-402");
            });
  }
}
