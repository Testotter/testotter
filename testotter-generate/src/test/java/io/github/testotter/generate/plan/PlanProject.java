package io.github.testotter.generate.plan;

import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.verify.CurrentSpec;
import io.github.testotter.core.verify.VerifyInput;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Pending;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A project for the planner: specs whose clauses are built into a given verifier state. */
final class PlanProject {

  static final Path DIR = Path.of("project").toAbsolutePath();
  static final Pending PENDING = new Pending("PAY-1", LocalDate.of(2027, 1, 31));
  static final String REFUND = "specs/refund.md";

  final List<DiscoveredTest> tests = new ArrayList<>();
  final Map<String, String> testHashes = new HashMap<>();
  final Map<Path, String> fixtureHashes = new HashMap<>();
  private final Map<String, PlanSpec> specs = new LinkedHashMap<>();

  /** A spec of the project; created on first use. */
  PlanSpec spec(final String path) {
    return specs.computeIfAbsent(path, key -> new PlanSpec(this, key));
  }

  VerifyInput input() {
    final List<CurrentSpec> current = new ArrayList<>();
    final Map<String, LockFile> locks = new HashMap<>();
    for (final PlanSpec spec : specs.values()) {
      current.add(spec.current());
      locks.put(
          spec.path, LockFile.of(spec.path, spec.lockedClass, "sha256:fixture", spec.entries));
    }
    return new VerifyInput(
        DIR, current, locks, Optional.empty(), tests, testHashes, fixtureHashes, List.of(), true);
  }

  Plan plan() {
    return plan(List.of(), List.of(), false, false);
  }

  Plan plan(
      final List<String> specPaths,
      final List<ClauseId> clauses,
      final boolean force,
      final boolean tdd) {
    return Planner.plan(new PlanInput(input(), specPaths, clauses, force, tdd));
  }

  static ClauseId id(final String value) {
    return new ClauseId(value);
  }

  /** The IDs of a unit's targets. */
  static List<String> targets(final GenerationUnit unit) {
    return unit.targets().stream().map(target -> target.clause().id().value()).toList();
  }

  /** A spec with one clause in every state a spec can report. */
  static PlanProject everyState() {
    final PlanProject project = new PlanProject();
    project
        .spec(REFUND)
        .inSync("REFUND-001")
        .missing("REFUND-002")
        .specChanged("REFUND-003")
        .inputsChanged("REFUND-004")
        .testEdited("REFUND-005")
        .duplicate("REFUND-006")
        .pending("REFUND-007")
        .pendingWithTest("REFUND-008")
        .renamed("REFUND-009", "REFUND-099")
        .removed("REFUND-010");
    return project;
  }
}
