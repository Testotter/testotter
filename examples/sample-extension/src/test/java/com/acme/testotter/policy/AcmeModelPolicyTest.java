package com.acme.testotter.policy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.policy.AgentCallView;
import io.github.testotter.spi.policy.EffectiveConfigView;
import io.github.testotter.spi.policy.PolicyDecision;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AcmeModelPolicyTest {

  private static AgentCallView call(final String model) {
    return new AgentCallView("generate", "anthropic", model, Map.of(), List.of(), 100);
  }

  private static AcmeModelPolicy policy(final Map<String, String> settings) {
    final AcmeModelPolicy policy = new AcmeModelPolicy();
    policy.init(new ExtensionContext(AcmeModelPolicy.EXTENSION_ID, settings));
    return policy;
  }

  @Test
  void allowsOnlyTheDefaultModelWithoutSettings() {
    final AcmeModelPolicy policy = policy(Map.of());

    assertThat(policy.checkAgentCall(call(AcmeModelPolicy.DEFAULT_MODEL)))
        .isEqualTo(PolicyDecision.allow());
    assertThat(policy.checkAgentCall(call("claude-opus")))
        .isEqualTo(
            PolicyDecision.deny(
                "Acme allows only the model acme-approved-model, the call names model"
                    + " claude-opus"));
    assertThat(policy.checkAgentCall(call("")))
        .isEqualTo(
            PolicyDecision.deny(
                "Acme allows only the model acme-approved-model, the call names no model"));
  }

  @Test
  void theModelSettingNamesTheAllowedModel() {
    final AcmeModelPolicy policy = policy(Map.of("model", " claude-sonnet "));

    assertThat(policy.checkAgentCall(call("claude-sonnet"))).isEqualTo(PolicyDecision.allow());
    assertThat(policy.checkAgentCall(call(AcmeModelPolicy.DEFAULT_MODEL)))
        .isInstanceOf(PolicyDecision.Deny.class);
  }

  @Test
  void aBlankModelSettingFailsInit() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> policy(Map.of("model", " ")))
        .withMessage("the setting 'model' must not be blank");
  }

  @Test
  void theConfigurationIsAlwaysAllowed() {
    final AcmeModelPolicy policy = policy(Map.of());

    assertThat(
            policy.checkConfig(
                new EffectiveConfigView(Map.of("agent.generate.settings.model", "other"))))
        .isEqualTo(PolicyDecision.allow());
    assertThat(policy.id()).isEqualTo("acme-model-policy");
    assertThat(policy.spiRange()).isEqualTo("[0.1,1.0)");
  }
}
