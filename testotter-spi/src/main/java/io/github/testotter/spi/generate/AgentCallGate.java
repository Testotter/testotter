package io.github.testotter.spi.generate;

import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.policy.AgentCallView;
import java.util.List;

/**
 * Wraps every agent call of a generation operation with policy and audit (LLD §14, §28). The engine
 * implements it over its policy chain and audit log; the generation pipeline calls {@link #check}
 * immediately before and {@link #record} after each call.
 */
public interface AgentCallGate {

  /**
   * Asks every policy enforcer whether the call may be made. A denial is recorded as a {@code
   * denied} audit record before the exception is thrown.
   *
   * @param call the call as policies see it
   * @param clauseIds the clause IDs of the call, for the audit record
   * @param redactions the redactions made in the call's context and prompt
   * @throws io.github.testotter.model.TestotterException {@code TOE-401} if a policy denies the
   *     call; {@code TOE-402} if a required audit sink fails while recording the denial
   */
  void check(AgentCallView call, List<String> clauseIds, int redactions);

  /**
   * Records a call that was made, with its usage and outcome.
   *
   * @param call the call as policies saw it
   * @param clauseIds the clause IDs of the call
   * @param redactions the redactions made in the call's context and prompt
   * @param modelId the model that answered, or the configured model if the call failed
   * @param usage the usage of the call, zero if it failed
   * @param outcome what the pipeline made of the answer
   * @throws io.github.testotter.model.TestotterException {@code TOE-402} if a required audit sink
   *     fails
   */
  void record(
      AgentCallView call,
      List<String> clauseIds,
      int redactions,
      String modelId,
      Usage usage,
      AgentCallOutcome outcome);
}
