package io.github.testotter.engine.policy;

import io.github.testotter.engine.audit.AuditContext;
import io.github.testotter.engine.audit.AuditLog;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.audit.AuditRecord;
import io.github.testotter.spi.policy.AgentCallView;
import io.github.testotter.spi.policy.EffectiveConfigView;
import io.github.testotter.spi.policy.PolicyDecision;
import io.github.testotter.spi.policy.PolicyEnforcer;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Asks every policy enforcer, in order (LLD §28.1). All must allow; the first denial is written to
 * the audit log and stops the operation with {@code TOE-401}. There is no override.
 */
public final class PolicyChain {

  /** An operation was denied by a policy enforcer. */
  public static final String DENIED = "TOE-401";

  private static final String DENIED_OUTCOME = "denied";

  private final List<PolicyEnforcer> enforcers;
  private final AuditLog audit;
  private final AuditContext context;

  /**
   * Creates the chain.
   *
   * @param enforcers the enforcers, in the order they are asked
   * @param audit where denials are recorded
   * @param context what every audit record shares
   */
  public PolicyChain(
      final List<PolicyEnforcer> enforcers, final AuditLog audit, final AuditContext context) {
    this.enforcers = List.copyOf(enforcers);
    this.audit = Objects.requireNonNull(audit, "audit");
    this.context = Objects.requireNonNull(context, "context");
  }

  /**
   * Checks the effective configuration before an operation. A denial is recorded with the
   * operation, the configured generation adapter and model (empty if not set), no clauses, no files
   * and no usage.
   *
   * @param operation the engine operation, such as {@code verify} or {@code generate}
   * @param config the effective configuration
   * @throws TestotterException {@code TOE-401} if an enforcer denies the configuration
   */
  public void checkConfig(final String operation, final EffectiveConfigView config) {
    Objects.requireNonNull(operation, "operation");
    Objects.requireNonNull(config, "config");
    check(
        enforcer -> enforcer.checkConfig(config),
        (enforcer, reason) ->
            new Denial(
                "policy %s denied the configuration for %s: %s"
                    .formatted(enforcer.id(), operation, reason),
                record(
                    operation,
                    List.of(),
                    config.get("agent.generate.adapter").orElse(""),
                    config.get("agent.generate.settings.model").orElse(""),
                    List.of(),
                    0,
                    reason)));
  }

  /**
   * Checks an agent call immediately before it is made. A denial is recorded with the call's
   * adapter, model and context files.
   *
   * @param call the agent call
   * @param clauseIds the clauses the call is for
   * @param redactions the number of redactions applied to its context
   * @throws TestotterException {@code TOE-401} if an enforcer denies the call
   */
  public void checkAgentCall(
      final AgentCallView call, final List<String> clauseIds, final int redactions) {
    Objects.requireNonNull(call, "call");
    final List<String> clauses = List.copyOf(clauseIds);
    check(
        enforcer -> enforcer.checkAgentCall(call),
        (enforcer, reason) ->
            new Denial(
                "policy %s denied the %s call to %s model %s: %s"
                    .formatted(
                        enforcer.id(), call.operation(), call.adapterId(), call.modelId(), reason),
                record(
                    call.operation(),
                    clauses,
                    call.adapterId(),
                    call.modelId(),
                    call.contextFiles(),
                    redactions,
                    reason)));
  }

  private void check(
      final Function<PolicyEnforcer, PolicyDecision> ask, final DenialFactory denial) {
    for (final PolicyEnforcer enforcer : enforcers) {
      if (ask.apply(enforcer) instanceof PolicyDecision.Deny deny) {
        throw deny(enforcer, denial.create(enforcer, deny.reason()));
      }
    }
  }

  /** Records the denial, then returns the exception; a failing required sink is suppressed. */
  private TestotterException deny(final PolicyEnforcer enforcer, final Denial denial) {
    final TestotterException denied =
        new TestotterException(
            DENIED,
            denial.message(),
            "change the configuration, or the settings of policy extension "
                + enforcer.id()
                + "; a denial cannot be overridden");
    try {
      audit.record(denial.record());
    } catch (TestotterException e) {
      denied.addSuppressed(e);
    }
    return denied;
  }

  private AuditRecord record(
      final String operation,
      final List<String> clauseIds,
      final String adapterId,
      final String modelId,
      final List<String> contextFiles,
      final int redactions,
      final String reason) {
    return new AuditRecord(
        context.clock().instant(),
        context.testotterVersion(),
        operation,
        context.user(),
        context.projectId(),
        clauseIds,
        adapterId,
        modelId,
        contextFiles,
        redactions,
        0,
        0,
        BigDecimal.ZERO,
        DENIED_OUTCOME,
        Optional.of(reason));
  }

  /** Builds the denial for an enforcer and its reason. */
  @FunctionalInterface
  private interface DenialFactory {
    Denial create(PolicyEnforcer enforcer, String reason);
  }

  /** The message of a denial and its audit record. */
  private record Denial(String message, AuditRecord record) {}
}
