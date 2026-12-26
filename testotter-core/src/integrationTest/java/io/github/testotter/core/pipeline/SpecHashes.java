package io.github.testotter.core.pipeline;

import io.github.testotter.core.hash.ClauseNormalizer;
import io.github.testotter.core.hash.InputsHash;
import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.core.steering.LoadedSteering;
import io.github.testotter.core.steering.SteeringResolver;
import io.github.testotter.core.verify.CurrentSpec;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.SupportIndex;
import io.github.testotter.spi.lang.TestDiscovery;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** The current hashes of a spec (LLD §8) and the lock file that would match them. */
final class SpecHashes {

  private SpecHashes() {}

  /** The current {@code clauseHash} and {@code inputsHash} of every clause of a spec. */
  static CurrentSpec of(
      final ParsedSpec file,
      final Optional<LockFile> lock,
      final LoadedSteering steering,
      final LanguageAdapter adapter,
      final ProjectLayout layout,
      final SupportIndex support) {
    final Spec spec = file.spec().orElseThrow();
    final String subjectHash = adapter.describeSubject(spec, layout).hash();
    final Map<ClauseId, String> clauseHashes = new HashMap<>();
    final Map<ClauseId, String> inputsHashes = new HashMap<>();
    for (final Clause clause : spec.clauses()) {
      final boolean manual =
          lock.map(found -> found.clauses().get(clause.id()))
              .map(entry -> entry.provenance().isManual())
              .orElse(false);
      clauseHashes.put(clause.id(), ClauseNormalizer.clauseHash(file.file().text(), clause));
      inputsHashes.put(
          clause.id(),
          InputsHash.of(
              SteeringResolver.resolve(steering, spec, clause).hash(),
              subjectHash,
              support.hash(),
              InputsHash.templateId(manual, adapter.promptTemplate(spec.level()).id()),
              InputsHash.pendingFlag(spec, clause, false)));
    }
    return new CurrentSpec(spec, clauseHashes, inputsHashes);
  }

  /** The lock file with the current hashes, keeping the locked tests and provenance. */
  static LockFile currentLock(
      final LockFile lock,
      final CurrentSpec spec,
      final TestDiscovery discovery,
      final Map<String, String> testHashes,
      final Map<Path, String> fixtureHashes) {
    final Map<ClauseId, LockEntry> entries = new HashMap<>();
    lock.clauses()
        .forEach((id, entry) ->
            entries.put(
                id,
                new LockEntry(
                    spec.clauseHashes().getOrDefault(id, entry.clauseHash()),
                    spec.inputsHashes().getOrDefault(id, entry.inputsHash()),
                    entry.test(),
                    testHashes.getOrDefault(entry.test(), entry.testHash()),
                    entry.assertedThenSteps(),
                    entry.previousIds(),
                    entry.provenance(),
                    entry.review())));
    final String fixtureHash =
        discovery.tests().stream()
            .filter(test -> test.managed() && test.id().startsWith(lock.testClass() + "#"))
            .findFirst()
            .map(test -> fixtureHashes.get(test.file()))
            .orElse(lock.fixtureHash());
    return LockFile.of(lock.spec(), lock.testClass(), fixtureHash, entries);
  }
}
