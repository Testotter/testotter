package com.acme.testotter.policy;

import io.github.testotter.spi.policy.AgentCallView;
import io.github.testotter.spi.policy.PolicyEnforcer;
import io.github.testotter.tck.PolicyEnforcerContract;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The Acme model policy passes its contract, for an allowed and a denied call. */
class AcmeModelPolicyContractTest extends PolicyEnforcerContract {

  @Override
  protected PolicyEnforcer extension() {
    return new AcmeModelPolicy();
  }

  @Override
  protected List<AgentCallView> agentCalls() {
    final List<AgentCallView> calls = new ArrayList<>(super.agentCalls());
    calls.add(
        new AgentCallView(
            "generate", "scripted", AcmeModelPolicy.DEFAULT_MODEL, Map.of(), List.of(), 10));
    return calls;
  }
}
