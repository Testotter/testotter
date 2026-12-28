package io.github.testotter.engine.fixtures;

import io.github.testotter.spi.policy.AgentCallView;
import io.github.testotter.spi.policy.EffectiveConfigView;
import io.github.testotter.spi.policy.PolicyDecision;
import io.github.testotter.spi.policy.PolicyEnforcer;

/** Allows every configuration and denies every agent call. */
public final class DenyCallsPolicy implements PolicyEnforcer {

  @Override
  public String id() {
    return "deny-calls";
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
    return PolicyDecision.deny("no agent calls");
  }
}
