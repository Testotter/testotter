package io.github.testotter.generate.orchestrate;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.generate.AgentCallGate;
import io.github.testotter.spi.generate.AgentCallOutcome;
import io.github.testotter.spi.policy.AgentCallView;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** A gate that records checks and outcomes, and denies every call when given a reason. */
final class RecordingGate implements AgentCallGate {

  /** One audit record: the call, its clauses, model, usage and outcome ("denied" for denials). */
  record Entry(
      AgentCallView call,
      List<String> clauseIds,
      int redactions,
      String modelId,
      Usage usage,
      String outcome) {}

  final List<Entry> records = new ArrayList<>();
  final List<AgentCallView> checks = new ArrayList<>();
  private final Optional<String> denial;

  RecordingGate() {
    this(Optional.empty());
  }

  RecordingGate(final Optional<String> denial) {
    this.denial = denial;
  }

  @Override
  public void check(final AgentCallView call, final List<String> clauseIds, final int redactions) {
    checks.add(call);
    if (denial.isPresent()) {
      records.add(new Entry(call, clauseIds, redactions, call.modelId(), Usage.ZERO, "denied"));
      throw new TestotterException(
          "TOE-401", "policy test denied the generate call: " + denial.get(), "change the policy");
    }
  }

  @Override
  public void record(
      final AgentCallView call,
      final List<String> clauseIds,
      final int redactions,
      final String modelId,
      final Usage usage,
      final AgentCallOutcome outcome) {
    records.add(new Entry(call, clauseIds, redactions, modelId, usage, outcome.auditName()));
  }

  List<String> outcomes() {
    return records.stream().map(Entry::outcome).toList();
  }
}
