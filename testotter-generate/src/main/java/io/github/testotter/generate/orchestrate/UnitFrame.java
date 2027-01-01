package io.github.testotter.generate.orchestrate;

import io.github.testotter.core.steering.EffectiveSteering;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.generate.plan.PlannedClause;
import io.github.testotter.generate.plan.PlannedRemoval;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Pending;
import io.github.testotter.spi.lang.MergeRequest;
import io.github.testotter.spi.lang.PromptTemplate;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * What stays the same for every attempt of a unit.
 *
 * @param unit the unit
 * @param testClass the planned test class
 * @param plannedPath the planned file, relative to the project
 * @param managedRoot the managed test source root of the spec's level, relative to the project
 * @param steering the effective steering of each target clause, with its {@code > impl:} notes
 * @param allowedTypes the production and support types a test may use (G010)
 * @param template the prompt template of the spec's level
 * @param file where the class is written: the existing managed file, else the planned one
 * @param prepared the unit's deterministic edits, applied before the agent's class is merged
 * @param pending the {@code @TestotterPending} of the targets generated red in TDD mode
 * @param redAllowed the clauses whose tests may fail: pending clauses while pending is enabled
 * @param methodNames the test method name of each target clause, from the language adapter (empty
 *     when the agent chooses them, T10.10)
 */
record UnitFrame(
    GenerationUnit unit,
    String testClass,
    Path plannedPath,
    Path managedRoot,
    Map<ClauseId, EffectiveSteering> steering,
    Set<String> allowedTypes,
    PromptTemplate template,
    Path file,
    Prepared prepared,
    Map<ClauseId, Pending> pending,
    Set<ClauseId> redAllowed,
    Map<ClauseId, String> methodNames) {

  UnitFrame {
    Objects.requireNonNull(unit, "unit");
    Objects.requireNonNull(testClass, "testClass");
    Objects.requireNonNull(plannedPath, "plannedPath");
    Objects.requireNonNull(managedRoot, "managedRoot");
    steering = Map.copyOf(steering);
    allowedTypes = Set.copyOf(allowedTypes);
    Objects.requireNonNull(template, "template");
    Objects.requireNonNull(file, "file");
    Objects.requireNonNull(prepared, "prepared");
    pending = Map.copyOf(pending);
    redAllowed = Set.copyOf(redAllowed);
    methodNames = Map.copyOf(methodNames);
  }

  /** The target clause IDs, in target order. */
  List<ClauseId> clauseIds() {
    return unit.targets().stream().map(target -> target.clause().id()).toList();
  }

  /** The target clause IDs as text, in target order. */
  List<String> clauseIdValues() {
    return clauseIds().stream().map(ClauseId::value).toList();
  }

  /** The target with an ID. */
  Optional<PlannedClause> target(final ClauseId id) {
    return unit.targets().stream().filter(target -> target.clause().id().equals(id)).findFirst();
  }

  /** Whether a target is a pending clause generated red in TDD mode (LLD §10.5). */
  boolean expectsRed(final ClauseId id) {
    return target(id).map(target -> target.state() == VerifyState.PENDING).orElse(false);
  }

  /** The request that merges an answer into the managed class (LLD §10.6). */
  MergeRequest merge(final String generated) {
    return new MergeRequest(
        file,
        prepared.existing(),
        Optional.of(generated),
        clauseIds(),
        unit.removals().stream().map(PlannedRemoval::clause).toList(),
        pending,
        prepared.resolved());
  }
}
