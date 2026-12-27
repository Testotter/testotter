package io.github.testotter.engine.fixtures;

import io.github.testotter.spi.policy.AgentCallView;
import io.github.testotter.spi.policy.EffectiveConfigView;
import io.github.testotter.spi.policy.PolicyDecision;
import io.github.testotter.spi.policy.PolicyEnforcer;

/** Denies every configuration whose {@code language} is {@code java}, and every agent call. */
public final class DenyVerifyPolicy implements PolicyEnforcer {

  @Override
  public String id() {
    return "deny-java";
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  @Override
  public PolicyDecision checkConfig(final EffectiveConfigView config) {
    return config.get("language").filter("java"::equals).isPresent()
        ? PolicyDecision.deny("java projects are not allowed here")
        : PolicyDecision.allow();
  }

  @Override
  public PolicyDecision checkAgentCall(final AgentCallView call) {
    return PolicyDecision.deny("no agent calls");
  }
}
