package io.github.testotter.tck;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.policy.AgentCallView;
import io.github.testotter.spi.policy.EffectiveConfigView;
import io.github.testotter.spi.policy.PolicyDecision;
import io.github.testotter.spi.policy.PolicyEnforcer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Contract for a {@link PolicyEnforcer} (LLD §29): decisions are pure functions of their input, and
 * every denial carries a reason. The inputs come from {@link #configs()} and {@link #agentCalls()};
 * override them to reach the enforcer's denials.
 */
// The checks are public: they are API that extension projects inherit from another package.
@SuppressWarnings("PMD.JUnitJupiterTestShouldBePackagePrivate")
public abstract class PolicyEnforcerContract extends ExtensionContract<PolicyEnforcer> {

  /** Creates the contract. */
  protected PolicyEnforcerContract() {
    super();
  }

  /**
   * Returns the policy enforcer under test.
   *
   * @return the policy enforcer under test
   */
  @Override
  protected abstract PolicyEnforcer extension();

  /**
   * Returns the configurations to check.
   *
   * @return by default an empty configuration and one with a generation agent
   */
  protected List<EffectiveConfigView> configs() {
    return List.of(
        new EffectiveConfigView(Map.of()),
        new EffectiveConfigView(
            Map.of(
                "agent.generate.adapter", "anthropic",
                "agent.generate.settings.model", "claude-sonnet-5-6")));
  }

  /**
   * Returns the agent calls to check.
   *
   * @return by default one generation call
   */
  protected List<AgentCallView> agentCalls() {
    return List.of(
        new AgentCallView(
            "generate",
            "anthropic",
            "claude-sonnet-5-6",
            Map.of("model", "claude-sonnet-5-6"),
            List.of("src/main/java/com/example/Refund.java"),
            1200));
  }

  /** Repeated checks, on the same and on a new instance, give equal decisions. */
  @Test
  public void decisionsArePure() {
    final PolicyEnforcer first = initialised();
    final PolicyEnforcer second = initialised();
    assertThat(decisions(first)).as("repeated decisions").isEqualTo(decisions(first));
    assertThat(decisions(second)).as("decisions of a new instance").isEqualTo(decisions(first));
  }

  /** Every denial has a non-blank reason. */
  @Test
  public void denialsCarryAReason() {
    final List<PolicyDecision> decisions = decisions(initialised());
    assertThat(decisions).as("decisions").doesNotContainNull();
    assertThat(
            decisions.stream()
                .filter(PolicyDecision.Deny.class::isInstance)
                .map(PolicyDecision.Deny.class::cast)
                .map(PolicyDecision.Deny::reason)
                .toList())
        .as("denial reasons")
        .allSatisfy(reason -> assertThat(reason).isNotBlank());
  }

  private List<PolicyDecision> decisions(final PolicyEnforcer enforcer) {
    final List<PolicyDecision> decisions = new ArrayList<>();
    configs().forEach(config -> decisions.add(enforcer.checkConfig(config)));
    agentCalls().forEach(call -> decisions.add(enforcer.checkAgentCall(call)));
    return decisions;
  }

  private PolicyEnforcer initialised() {
    final PolicyEnforcer enforcer = extension();
    enforcer.init(new ExtensionContext(enforcer.id(), Map.of()));
    return enforcer;
  }
}
