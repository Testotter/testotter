package io.github.testotter.engine;

import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.lock.LockStore;
import io.github.testotter.core.lock.Provenance;
import io.github.testotter.core.spec.Steps;
import io.github.testotter.core.verify.ClauseVerdict;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.StepKind;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Accepts hand-written managed tests into the lock (LLD §11.1, §16.4): {@code provenance.agent =
 * "manual"} and an empty {@code templateId}. Locking is all or nothing.
 */
final class ManualLock {

  private final ProjectSnapshot snapshot;
  private final List<ClauseVerdict> verdicts;
  private final Instant now;
  private final String version;

  /**
   * Creates the operation.
   *
   * @param snapshot the project
   * @param verdicts the verify verdicts of the project
   * @param now when the entries are locked
   * @param version the Testotter version
   */
  ManualLock(
      final ProjectSnapshot snapshot,
      final List<ClauseVerdict> verdicts,
      final Instant now,
      final String version) {
    this.snapshot = snapshot;
    this.verdicts = List.copyOf(verdicts);
    this.now = now.truncatedTo(ChronoUnit.SECONDS);
    this.version = version;
  }

  /** Locks the clauses of the options, or refuses them all. */
  LockResult lock(final Path projectDir, final LockOptions options) {
    final LockTargets targets = LockTargets.find(snapshot, verdicts, options);
    if (!targets.refused().isEmpty() || targets.tests().isEmpty()) {
      return new LockResult(options.spec(), List.of(), targets.refused());
    }
    final Optional<LockFile> existing = Optional.ofNullable(snapshot.locks().get(options.spec()));
    final Map<ClauseId, LockEntry> entries = new LinkedHashMap<>();
    existing.ifPresent(lock -> entries.putAll(lock.clauses()));
    targets
        .tests()
        .forEach((clause, test) ->
            entries.put(clause.id(), entry(options.spec(), clause, test, existing)));
    final DiscoveredTest first = targets.tests().values().iterator().next();
    new LockStore(projectDir)
        .write(
            LockFile.of(
                options.spec(),
                targets.testClass().orElseThrow(),
                snapshot.fixtureHashes().get(first.file()),
                entries));
    return new LockResult(
        options.spec(), targets.tests().keySet().stream().map(Clause::id).toList(), List.of());
  }

  private LockEntry entry(
      final String spec,
      final Clause clause,
      final DiscoveredTest test,
      final Optional<LockFile> existing) {
    final ClauseInputs inputs =
        snapshot
            .clauseInputs(spec, clause.id())
            .orElseThrow(() -> new IllegalStateException("no hashes for " + clause.id()));
    final List<ClauseId> previousIds =
        existing
            .map(lock -> lock.clauses().get(clause.id()))
            .map(LockEntry::previousIds)
            .orElse(List.of());
    return new LockEntry(
        inputs.clauseHash(),
        inputs.inputsHash(true),
        test.id(),
        snapshot.testHashes().get(test.id()),
        thenSteps(clause),
        previousIds,
        new Provenance(
            Provenance.MANUAL,
            "",
            "",
            inputs.steeringHash(),
            inputs.subjectHash(),
            inputs.supportHash(),
            false,
            now,
            version),
        Optional.empty());
  }

  /** The indexes of the clause's Then steps: a locked hand-written test vouches for all of them. */
  private static List<Integer> thenSteps(final Clause clause) {
    final List<StepKind> kinds = Steps.effectiveKinds(clause.steps());
    return IntStream.range(0, kinds.size())
        .filter(i -> kinds.get(i) == StepKind.THEN)
        .boxed()
        .toList();
  }
}
