package io.github.testotter.generate.orchestrate;

import io.github.testotter.core.hash.InputsHash;
import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.project.ClauseInputs;
import io.github.testotter.core.project.ProjectSnapshot;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.generate.GenerateErrors;
import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.generate.plan.PlannedClause;
import io.github.testotter.generate.plan.PlannedRemoval;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Level;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import io.github.testotter.spi.lang.GeneratedFile;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.MergeRequest;
import io.github.testotter.spi.lang.MergeResult;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.TestOutcome;
import io.github.testotter.spi.lang.TestStatus;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The deterministic edits of a unit, before any agent call (LLD §5.5, §10.6): the methods of
 * removed clauses are deleted, and a clause whose pending marker was removed loses its {@code
 * \@TestotterPending} and is relocked if its test now passes. Its test still failing makes it a
 * target of the validation loop.
 */
final class Preparation {

  /** The detail of a resolved pending clause. */
  static final String RESOLVED = "pending marker removed; the test passes";

  private final LanguageAdapter language;
  private final ProjectLayout layout;
  private final ProjectSnapshot snapshot;
  private final GenerationSettings settings;

  Preparation(
      final LanguageAdapter language,
      final ProjectLayout layout,
      final ProjectSnapshot snapshot,
      final GenerationSettings settings) {
    this.language = language;
    this.layout = layout;
    this.snapshot = snapshot;
    this.settings = settings;
  }

  /** Applies the edits; {@code file} is where the class is written, relative to the project. */
  Prepared prepare(final GenerationUnit unit, final Path file) {
    final Optional<String> existing = unit.existingClass().map(this::read);
    final List<ClauseId> removals = unit.removals().stream().map(PlannedRemoval::clause).toList();
    final List<ClauseId> candidates =
        unit.targets().stream()
            .filter(target -> resolvable(unit, target))
            .map(target -> target.clause().id())
            .toList();
    if (removals.isEmpty() && candidates.isEmpty()) {
      return new Prepared(unit, existing, Optional.empty(), List.of(), List.of());
    }
    MergeResult merged = merge(file, existing, removals, candidates);
    final List<ClauseId> resolved = passing(unit, file, merged, candidates);
    if (!resolved.equals(candidates)) {
      merged = merge(file, existing, removals, resolved);
    }
    final List<ClauseResult> results = new ArrayList<>();
    final boolean ran = runs(unit);
    for (final ClauseId id : resolved) {
      results.add(
          new ClauseResult(
              unit.specPath(),
              id,
              ClauseStatus.ACCEPTED,
              Optional.of(ran ? RESOLVED : "pending marker removed; " + UnitResults.NOT_RUN)));
    }
    final GenerationUnit remaining =
        new GenerationUnit(
            unit.specPath(),
            unit.spec(),
            unit.targets().stream()
                .filter(target -> !resolved.contains(target.clause().id()))
                .toList(),
            unit.removals(),
            unit.renames(),
            unit.existingClass());
    return new Prepared(
        remaining,
        merged.source(),
        Optional.of(new MergedFile(file, merged.source(), false, merged.tests())),
        resolved,
        results);
  }

  /**
   * Whether a target only lost its pending marker: its managed test is still pending and its lock
   * entry matches the current inputs with the pending flag set (LLD §5.5).
   */
  private boolean resolvable(final GenerationUnit unit, final PlannedClause target) {
    if (target.state() != VerifyState.INPUTS_CHANGED
        || target.pending().isPresent()
        || target.test().flatMap(test -> test.pending()).isEmpty()) {
      return false;
    }
    final Optional<LockEntry> entry =
        Optional.ofNullable(snapshot.locks().get(unit.specPath()))
            .map(LockFile::clauses)
            .map(clauses -> clauses.get(target.clause().id()));
    final Optional<ClauseInputs> inputs =
        snapshot.clauseInputs(unit.specPath(), target.clause().id());
    return entry.isPresent()
        && inputs.isPresent()
        && entry
            .get()
            .inputsHash()
            .equals(
                InputsHash.of(
                    inputs.get().steeringHash(),
                    inputs.get().subjectHash(),
                    inputs.get().supportHash(),
                    InputsHash.templateId(
                        entry.get().provenance().isManual(), inputs.get().templateId()),
                    InputsHash.PENDING));
  }

  /** The candidates whose tests compile and pass without their pending annotation. */
  private List<ClauseId> passing(
      final GenerationUnit unit,
      final Path file,
      final MergeResult merged,
      final List<ClauseId> candidates) {
    if (candidates.isEmpty() || merged.source().isEmpty()) {
      return List.of();
    }
    final ProjectLayout levelLayout = layout.forLevel(unit.spec().level());
    if (!language
        .compile(List.of(new GeneratedFile(file, merged.source().get())), levelLayout)
        .errors()
        .isEmpty()) {
      return List.of();
    }
    if (!runs(unit)) {
      return candidates;
    }
    final List<String> ids = candidates.stream().map(id -> merged.tests().get(id)).toList();
    final List<TestOutcome> outcomes =
        language.run(ids, levelLayout, settings.testTimeout()).outcomes();
    final List<ClauseId> passing = new ArrayList<>();
    for (int i = 0; i < candidates.size(); i++) {
      if (outcomes.get(i).status() == TestStatus.PASSED) {
        passing.add(candidates.get(i));
      }
    }
    return List.copyOf(passing);
  }

  private boolean runs(final GenerationUnit unit) {
    return unit.spec().level() != Level.INTEGRATION || settings.runIntegration();
  }

  private MergeResult merge(
      final Path file,
      final Optional<String> existing,
      final List<ClauseId> removals,
      final List<ClauseId> resolved) {
    return language.merge(
        new MergeRequest(
            file, existing, Optional.empty(), List.of(), removals, Map.of(), resolved));
  }

  private String read(final Path file) {
    try {
      return Files.readString(layout.projectDir().resolve(file), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw GenerateErrors.unreadable(file.toString().replace('\\', '/'), e);
    }
  }
}
