package io.github.testotter.tck.trivial;

import io.github.testotter.spi.policy.AgentCallView;
import io.github.testotter.spi.policy.EffectiveConfigView;
import io.github.testotter.spi.policy.PolicyDecision;
import io.github.testotter.spi.policy.PolicyEnforcer;
import io.github.testotter.tck.PolicyEnforcerContract;

/** A trivial policy enforcer passes {@link PolicyEnforcerContract}. */
class TrivialPolicyEnforcerTest extends PolicyEnforcerContract {

  @Override
  protected PolicyEnforcer extension() {
    return new Trivial();
  }

  private static final class Trivial implements PolicyEnforcer {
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
      return PolicyDecision.allow();
    }

    @Override
    public PolicyDecision checkAgentCall(final AgentCallView call) {
      return PolicyDecision.allow();
    }
  }
}
