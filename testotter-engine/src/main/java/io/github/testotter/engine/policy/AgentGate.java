package io.github.testotter.engine.policy;

import io.github.testotter.engine.audit.AuditContext;
import io.github.testotter.engine.audit.AuditLog;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.audit.AuditRecord;
import io.github.testotter.spi.generate.AgentCallGate;
import io.github.testotter.spi.generate.AgentCallOutcome;
import io.github.testotter.spi.policy.AgentCallView;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The engine's {@link AgentCallGate} (LLD §28.3): the policy chain checks each agent call before it
 * is made, and the audit log records it afterwards.
 */
public final class AgentGate implements AgentCallGate {

  private final PolicyChain policies;
  private final AuditLog audit;
  private final AuditContext context;

  /**
   * Creates the gate.
   *
   * @param policies checks the calls
   * @param audit records the calls
   * @param context what every audit record shares
   */
  public AgentGate(final PolicyChain policies, final AuditLog audit, final AuditContext context) {
    this.policies = Objects.requireNonNull(policies, "policies");
    this.audit = Objects.requireNonNull(audit, "audit");
    this.context = Objects.requireNonNull(context, "context");
  }

  @Override
  public void check(final AgentCallView call, final List<String> clauseIds, final int redactions) {
    policies.checkAgentCall(call, clauseIds, redactions);
  }

  @Override
  public void record(
      final AgentCallView call,
      final List<String> clauseIds,
      final int redactions,
      final String modelId,
      final Usage usage,
      final AgentCallOutcome outcome) {
    audit.record(
        new AuditRecord(
            context.clock().instant(),
            context.testotterVersion(),
            call.operation(),
            context.user(),
            context.projectId(),
            clauseIds,
            call.adapterId(),
            modelId,
            call.contextFiles(),
            redactions,
            usage.inputTokens(),
            usage.outputTokens(),
            usage.costUsd(),
            outcome.auditName(),
            Optional.empty()));
  }
}
