package io.github.testotter.spi.policy;

import io.github.testotter.spi.TestotterExtension;

/**
 * Vetoes configurations and agent calls (LLD §28.1). All enabled enforcers must allow; the first
 * denial stops the operation. There is no override.
 */
public interface PolicyEnforcer extends TestotterExtension {

  /**
   * Checks the effective configuration, before every operation.
   *
   * @param config the effective configuration
   * @return allow, or deny with a reason
   */
  PolicyDecision checkConfig(EffectiveConfigView config);

  /**
   * Checks an agent call, immediately before it is made.
   *
   * @param call the agent call
   * @return allow, or deny with a reason
   */
  PolicyDecision checkAgentCall(AgentCallView call);
}
