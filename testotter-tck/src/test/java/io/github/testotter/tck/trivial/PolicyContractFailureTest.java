package io.github.testotter.tck.trivial;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.spi.policy.AgentCallView;
import io.github.testotter.spi.policy.EffectiveConfigView;
import io.github.testotter.spi.policy.PolicyDecision;
import io.github.testotter.spi.policy.PolicyEnforcer;
import io.github.testotter.tck.PolicyEnforcerContract;
import java.util.ArrayDeque;
import java.util.Deque;
import org.junit.jupiter.api.Test;

/** {@link PolicyEnforcerContract} fails broken extensions. */
// These tests call the contract checks directly to prove that each one fails on a broken extension.
@SuppressWarnings("JUnitMethodInvoked")
class PolicyContractFailureTest {

  @Test
  void anImpureEnforcerFails() {
    final Deque<PolicyDecision> answers = new ArrayDeque<>();
    final PolicyEnforcerContract contract =
        policy(
            new TrivialPolicyEnforcerTest.DenyModel() {
              @Override
              public PolicyDecision checkAgentCall(final AgentCallView call) {
                answers.push(
                    answers.isEmpty() ? PolicyDecision.allow() : PolicyDecision.deny("changed"));
                return answers.peek();
              }
            });

    assertThatThrownBy(contract::decisionsArePure).isInstanceOf(AssertionError.class);
  }

  @Test
  void anEnforcerReturningNullFails() {
    final PolicyEnforcerContract contract =
        policy(
            new TrivialPolicyEnforcerTest.DenyModel() {
              @Override
              public PolicyDecision checkConfig(final EffectiveConfigView config) {
                return null;
              }
            });

    assertThatThrownBy(contract::denialsCarryAReason).isInstanceOf(AssertionError.class);
  }

  private static PolicyEnforcerContract policy(final PolicyEnforcer enforcer) {
    return new PolicyEnforcerContract() {
      @Override
      protected PolicyEnforcer extension() {
        return enforcer;
      }
    };
  }
}
