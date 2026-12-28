package io.github.testotter.generate.write;

import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.lock.LockStore;
import io.github.testotter.core.lock.Provenance;
import io.github.testotter.core.project.ClauseInputs;
import io.github.testotter.core.project.ProjectSnapshot;
import io.github.testotter.generate.orchestrate.AcceptedUnit;
import io.github.testotter.generate.orchestrate.MergedFile;
import io.github.testotter.generate.orchestrate.UnitOutcome;
import io.github.testotter.generate.plan.PlannedRemoval;
import io.github.testotter.generate.prompt.ClauseAnswer;
import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Updates the lock file of a written unit (LLD §10.6, §11.1): accepted clauses get fresh entries
 * with provenance, resolved pending clauses a fresh {@code inputsHash} and {@code testHash}, and
 * removed clauses lose theirs. The lock file is deleted when no entry is left.
 */
public final class LockUpdate {

  private final LockStore store;
  private final Instant now;
  private final String version;

  /**
   * Creates the update.
   *
   * @param store the lock files
   * @param now when the entries are generated
   * @param version the Testotter version
   */
  public LockUpdate(final LockStore store, final Instant now, final String version) {
    this.store = store;
    this.now = now.truncatedTo(ChronoUnit.SECONDS);
    this.version = version;
  }

  /**
   * Updates the lock file of a unit whose class was written.
   *
   * @param outcome the unit's outcome, with a {@code write}
   * @param snapshot the project after the class was written
   * @throws io.github.testotter.model.TestotterException {@code TOE-103} if the lock file cannot be
   *     written
   */
  public void update(final UnitOutcome outcome, final ProjectSnapshot snapshot) {
    final String spec = outcome.unit().specPath();
    final MergedFile merged = outcome.write().orElseThrow();
    final Optional<LockFile> old = Optional.ofNullable(snapshot.locks().get(spec));
    final Map<ClauseId, LockEntry> entries = new LinkedHashMap<>();
    old.ifPresent(lock -> entries.putAll(lock.clauses()));
    outcome.unit().removals().stream().map(PlannedRemoval::clause).forEach(entries::remove);
    for (final ClauseId id : outcome.resolved()) {
      final LockEntry entry = entries.get(id);
      final ClauseInputs inputs = inputs(snapshot, spec, id);
      final String test = merged.tests().get(id);
      entries.put(
          id,
          new LockEntry(
              inputs.clauseHash(),
              inputs.inputsHash(entry.provenance().isManual()),
              test,
              snapshot.testHashes().get(test),
              entry.assertedThenSteps(),
              entry.previousIds(),
              entry.provenance(),
              Optional.empty()));
    }
    outcome.accepted().ifPresent(accepted -> accepted(accepted, snapshot, outcome, entries));
    if (entries.isEmpty() || merged.source().isEmpty()) {
      store.delete(spec);
      return;
    }
    final String anyTest = merged.tests().values().iterator().next();
    final DiscoveredTest discovered = snapshot.test(anyTest).orElseThrow();
    store.write(
        LockFile.of(
            spec,
            anyTest.substring(0, anyTest.indexOf('#')),
            snapshot.fixtureHashes().get(discovered.file()),
            entries));
  }

  private void accepted(
      final AcceptedUnit accepted,
      final ProjectSnapshot snapshot,
      final UnitOutcome outcome,
      final Map<ClauseId, LockEntry> entries) {
    final String spec = outcome.unit().specPath();
    for (final ClauseAnswer clause : accepted.answer().clauses()) {
      final ClauseInputs inputs = inputs(snapshot, spec, clause.id());
      final String test = accepted.file().tests().get(clause.id());
      final List<ClauseId> previousIds =
          Optional.ofNullable(entries.get(clause.id()))
              .map(LockEntry::previousIds)
              .orElse(List.of());
      entries.put(
          clause.id(),
          new LockEntry(
              inputs.clauseHash(),
              inputs.inputsHash(false),
              test,
              snapshot.testHashes().get(test),
              clause.assertedThenSteps(),
              previousIds,
              new Provenance(
                  accepted.adapterId(),
                  accepted.modelId(),
                  accepted.templateId(),
                  inputs.steeringHash(),
                  inputs.subjectHash(),
                  inputs.supportHash(),
                  outcome.unit().spec().contextBodies(),
                  now,
                  version),
              Optional.empty()));
    }
  }

  private static ClauseInputs inputs(
      final ProjectSnapshot snapshot, final String spec, final ClauseId id) {
    return snapshot
        .clauseInputs(spec, id)
        .orElseThrow(() -> new IllegalStateException("no hashes for " + spec + " " + id));
  }
}
