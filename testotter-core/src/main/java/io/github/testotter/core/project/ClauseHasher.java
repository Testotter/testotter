package io.github.testotter.core.project;

import io.github.testotter.core.hash.ClauseNormalizer;
import io.github.testotter.core.hash.InputsHash;
import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.lock.Provenance;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.core.steering.LoadedSteering;
import io.github.testotter.core.steering.SteeringResolver;
import io.github.testotter.core.verify.CurrentSpec;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Computes the current hashes of the clauses of a spec (LLD §8). */
final class ClauseHasher {

  private final LoadedSteering steering;
  private final LanguageAdapter adapter;
  private final ProjectLayout layout;
  private final String supportHash;
  private final boolean pendingEnabled;

  ClauseHasher(
      final LoadedSteering steering,
      final LanguageAdapter adapter,
      final ProjectLayout layout,
      final String supportHash,
      final boolean pendingEnabled) {
    this.steering = steering;
    this.adapter = adapter;
    this.layout = layout;
    this.supportHash = supportHash;
    this.pendingEnabled = pendingEnabled;
  }

  /** The {@code clauseHash} and {@code inputsHash} components of every clause, in spec order. */
  Map<ClauseId, ClauseInputs> hash(final ParsedSpec file, final Spec spec) {
    final String subjectHash = adapter.describeSubject(spec, layout).hash();
    final String templateId = adapter.promptTemplate(spec.level()).id();
    final Map<ClauseId, ClauseInputs> clauses = new LinkedHashMap<>();
    for (final Clause clause : spec.clauses()) {
      clauses.put(
          clause.id(),
          new ClauseInputs(
              ClauseNormalizer.clauseHash(file.file().text(), clause),
              SteeringResolver.resolve(steering, spec, clause).hash(),
              subjectHash,
              supportHash,
              templateId,
              InputsHash.pendingFlag(spec, clause, pendingEnabled)));
    }
    return clauses;
  }

  /**
   * The verifier's view of a spec: manual lock entries use an empty template ID in their {@code
   * inputsHash} (LLD §8, §11.1).
   */
  static CurrentSpec current(
      final Spec spec, final Map<ClauseId, ClauseInputs> clauses, final Optional<LockFile> lock) {
    final Map<ClauseId, String> clauseHashes = new LinkedHashMap<>();
    final Map<ClauseId, String> inputsHashes = new LinkedHashMap<>();
    clauses.forEach((id, inputs) -> {
      final boolean manual =
          lock.map(found -> found.clauses().get(id))
              .map(LockEntry::provenance)
              .map(Provenance::isManual)
              .orElse(false);
      clauseHashes.put(id, inputs.clauseHash());
      inputsHashes.put(id, inputs.inputsHash(manual));
    });
    return new CurrentSpec(spec, clauseHashes, inputsHashes);
  }
}
