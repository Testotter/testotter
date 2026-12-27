package io.github.testotter.tck.trivial;

import io.github.testotter.spi.policy.AgentCallView;
import io.github.testotter.spi.policy.EffectiveConfigView;
import io.github.testotter.spi.policy.PolicyDecision;
import io.github.testotter.spi.policy.PolicyEnforcer;
import io.github.testotter.tck.PolicyEnforcerContract;

/** A trivial enforcer that denies one model passes {@link PolicyEnforcerContract}. */
class TrivialPolicyEnforcerTest extends PolicyEnforcerContract {

  @Override
  protected PolicyEnforcer extension() {
    return new DenyModel();
  }

  /** Denies the model {@code claude-sonnet-5-6}, in the configuration and in agent calls. */
  static class DenyModel implements PolicyEnforcer {
    private static final String MODEL = "claude-sonnet-5-6";

    @Override
    public String id() {
      return "trivial-policy-enforcer";
    }

    @Override
    public String spiRange() {
      return "[0.1,1.0)";
    }

    @Override
    public PolicyDecision checkConfig(final EffectiveConfigView config) {
      return config.get("agent.generate.settings.model").filter(MODEL::equals).isPresent()
          ? PolicyDecision.deny("model " + MODEL + " is not allowed")
          : PolicyDecision.allow();
    }

    @Override
    public PolicyDecision checkAgentCall(final AgentCallView call) {
      return MODEL.equals(call.modelId())
          ? PolicyDecision.deny("model " + MODEL + " is not allowed")
          : PolicyDecision.allow();
    }
  }
}
