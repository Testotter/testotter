package io.github.testotter.engine.policy;

import io.github.testotter.engine.audit.AuditContext;
import io.github.testotter.engine.audit.AuditLog;
import io.github.testotter.spi.audit.AuditRecord;
import io.github.testotter.spi.audit.AuditSink;
import io.github.testotter.spi.policy.AgentCallView;
import io.github.testotter.spi.policy.EffectiveConfigView;
import io.github.testotter.spi.policy.PolicyDecision;
import io.github.testotter.spi.policy.PolicyEnforcer;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Enforcers, sinks and inputs for the policy tests. */
final class PolicyFixtures {

  static final Instant NOW = Instant.parse("2026-12-26T12:00:00Z");
  static final AuditContext CONTEXT =
      new AuditContext(Clock.fixed(NOW, ZoneOffset.UTC), "0.1.0", "ci-bot", "payments");
  static final String PROMPT = "Write a JUnit test for clause refund.full: ...";
  static final String DENIED_MODEL = "claude-opus-5-6";
  static final String REASON = "model " + DENIED_MODEL + " is not allowed";

  private PolicyFixtures() {}

  static PolicyChain chain(final List<PolicyEnforcer> enforcers, final List<AuditRecord> recorded) {
    return new PolicyChain(
        enforcers,
        new AuditLog(List.of(new MemorySink(recorded)), Set.of(), message -> {}),
        CONTEXT);
  }

  static AgentCallView call(final String model) {
    return new AgentCallView(
        "generate",
        "anthropic",
        model,
        Map.of("model", model),
        List.of("src/main/java/com/example/Refund.java"),
        PROMPT.length());
  }

  static EffectiveConfigView config(final String model) {
    return new EffectiveConfigView(
        Map.of("agent.generate.adapter", "anthropic", "agent.generate.settings.model", model));
  }

  /** Denies {@link #DENIED_MODEL} and notes every question in {@code asked}. */
  record DenyModel(String id, List<String> asked) implements PolicyEnforcer {
    @Override
    public String spiRange() {
      return "[0.1,1.0)";
    }

    @Override
    public PolicyDecision checkConfig(final EffectiveConfigView config) {
      asked.add(id + ":config");
      return decide(config.get("agent.generate.settings.model").orElse(""));
    }

    @Override
    public PolicyDecision checkAgentCall(final AgentCallView call) {
      asked.add(id + ":call");
      return decide(call.modelId());
    }

    private static PolicyDecision decide(final String requested) {
      return DENIED_MODEL.equals(requested) ? PolicyDecision.deny(REASON) : PolicyDecision.allow();
    }
  }

  /** Denies everything. */
  record DenyAll(String id) implements PolicyEnforcer {
    @Override
    public String spiRange() {
      return "[0.1,1.0)";
    }

    @Override
    public PolicyDecision checkConfig(final EffectiveConfigView config) {
      return PolicyDecision.deny("nothing is allowed");
    }

    @Override
    public PolicyDecision checkAgentCall(final AgentCallView call) {
      return PolicyDecision.deny("nothing is allowed");
    }
  }

  /** Keeps records in a list. */
  record MemorySink(List<AuditRecord> recorded) implements AuditSink {
    @Override
    public String id() {
      return "memory";
    }

    @Override
    public String spiRange() {
      return "[0.1,1.0)";
    }

    @Override
    public void record(final AuditRecord record) {
      recorded.add(record);
    }
  }

  /** Always fails. */
  record FailingSink(String id) implements AuditSink {
    @Override
    public String spiRange() {
      return "[0.1,1.0)";
    }

    @Override
    public void record(final AuditRecord record) {
      throw new IllegalStateException("audit service unavailable");
    }
  }
}
