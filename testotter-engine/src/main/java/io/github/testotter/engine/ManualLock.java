package io.github.testotter.engine;

import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.lock.LockStore;
import io.github.testotter.core.lock.Provenance;
import io.github.testotter.core.project.ClauseInputs;
import io.github.testotter.core.project.ProjectSnapshot;
import io.github.testotter.core.spec.Steps;
import io.github.testotter.core.verify.ClauseVerdict;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.StepKind;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.LanguageAdapter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * Accepts hand-written managed tests into the lock (LLD §11.1, §16.4): {@code provenance.agent =
 * "manual"} and an empty {@code templateId}. Renamed clauses are migrated instead (§12.5): the
 * adapter rewrites the test's clause ID, the old entry moves to the new ID with the old ID appended
 * to {@code previousIds} and a new {@code testHash}. Locking is all or nothing.
 */
final class ManualLock {

  private final ProjectSnapshot snapshot;
  private final List<ClauseVerdict> verdicts;
  private final Instant now;
  private final String version;
  private final LanguageAdapter adapter;
  private final Supplier<ProjectSnapshot> reload;

  /**
   * Creates the operation.
   *
   * @param snapshot the project
   * @param verdicts the verify verdicts of the project
   * @param now when the entries are locked
   * @param version the Testotter version
   * @param adapter rewrites the clause IDs of renamed clauses
   * @param reload reads the project again after a rename
   */
  ManualLock(
      final ProjectSnapshot snapshot,
      final List<ClauseVerdict> verdicts,
      final Instant now,
      final String version,
      final LanguageAdapter adapter,
      final Supplier<ProjectSnapshot> reload) {
    this.snapshot = snapshot;
    this.verdicts = List.copyOf(verdicts);
    this.now = now.truncatedTo(ChronoUnit.SECONDS);
    this.version = version;
    this.adapter = adapter;
    this.reload = reload;
  }

  /** Locks the clauses of the options, or refuses them all. */
  LockResult lock(final Path projectDir, final LockOptions options) {
    final LockTargets targets = LockTargets.find(snapshot, verdicts, options);
    if (!targets.refused().isEmpty() || targets.tests().isEmpty()) {
      return new LockResult(options.spec(), List.of(), targets.refused());
    }
    final ProjectSnapshot current = targets.renamed().isEmpty() ? snapshot : rename(targets);
    final Optional<LockFile> existing = Optional.ofNullable(snapshot.locks().get(options.spec()));
    final Map<ClauseId, LockEntry> entries = new LinkedHashMap<>();
    existing.ifPresent(lock -> entries.putAll(lock.clauses()));
    targets
        .tests()
        .forEach((clause, test) -> {
          if (targets.renamed().contains(clause)) {
            final ClauseId old = LockTargets.oldId(clause);
            entries.put(
                clause.id(),
                migrated(entries.remove(old), old, current.testHashes().get(test.id())));
          } else {
            entries.put(clause.id(), entry(current, options.spec(), clause, test, existing));
          }
        });
    final DiscoveredTest first = targets.tests().values().iterator().next();
    new LockStore(projectDir)
        .write(
            LockFile.of(
                options.spec(),
                targets.testClass().orElseThrow(),
                current.fixtureHashes().get(first.file()),
                entries));
    return new LockResult(
        options.spec(), targets.tests().keySet().stream().map(Clause::id).toList(), List.of());
  }

  /** Rewrites the clause IDs of the renamed tests and reads the project again. */
  private ProjectSnapshot rename(final LockTargets targets) {
    for (final Clause clause : targets.renamed()) {
      final DiscoveredTest test = targets.tests().get(clause);
      final String text = adapter.renameClause(test, clause.id());
      try {
        Files.writeString(test.file(), text, StandardCharsets.UTF_8);
      } catch (IOException e) {
        throw new UncheckedIOException("cannot write " + test.file(), e);
      }
    }
    return reload.get();
  }

  /** The old entry under the new ID: {@code previousIds} gains the old ID, the test a new hash. */
  private static LockEntry migrated(
      final LockEntry old, final ClauseId oldId, final String testHash) {
    final List<ClauseId> previousIds = new ArrayList<>(old.previousIds());
    previousIds.add(oldId);
    return new LockEntry(
        old.clauseHash(),
        old.inputsHash(),
        old.test(),
        testHash,
        old.assertedThenSteps(),
        previousIds,
        old.provenance(),
        old.review());
  }

  private LockEntry entry(
      final ProjectSnapshot current,
      final String spec,
      final Clause clause,
      final DiscoveredTest test,
      final Optional<LockFile> existing) {
    final ClauseInputs inputs =
        current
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
        current.testHashes().get(test.id()),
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
