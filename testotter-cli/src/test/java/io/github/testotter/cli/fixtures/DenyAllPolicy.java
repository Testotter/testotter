package io.github.testotter.cli.fixtures;

import io.github.testotter.spi.policy.AgentCallView;
import io.github.testotter.spi.policy.EffectiveConfigView;
import io.github.testotter.spi.policy.PolicyDecision;
import io.github.testotter.spi.policy.PolicyEnforcer;

/** Denies every configuration and every agent call. */
public final class DenyAllPolicy implements PolicyEnforcer {

  @Override
  public String id() {
    return "deny-all";
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  @Override
  public PolicyDecision checkConfig(final EffectiveConfigView config) {
    return PolicyDecision.deny("nothing runs here");
  }

  @Override
  public PolicyDecision checkAgentCall(final AgentCallView call) {
    return PolicyDecision.deny("no agent calls");
  }
}
