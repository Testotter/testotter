package io.github.testotter.generate.write;

import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.lock.LockStore;
import io.github.testotter.core.project.ProjectSnapshot;
import io.github.testotter.core.project.RenameMigration;
import io.github.testotter.generate.GenerateErrors;
import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.generate.plan.Plan;
import io.github.testotter.generate.plan.PlannedRename;
import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.LanguageAdapter;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Migrates clause renames before anything is generated, without an agent call (LLD §12.5): the
 * managed tests get the new clause IDs and the lock entries move, through the migration that {@code
 * lock} uses as well.
 */
public final class Renames {

  private final LanguageAdapter language;
  private final LockStore store;

  /**
   * Creates the migration.
   *
   * @param language rewrites the clause IDs
   * @param store the lock files
   */
  public Renames(final LanguageAdapter language, final LockStore store) {
    this.language = language;
    this.store = store;
  }

  /**
   * Migrates every rename of a plan.
   *
   * @param plan the plan
   * @param snapshot the project the plan was made on
   * @param reload reads the project again
   * @return one {@code ACCEPTED} result per migrated clause, {@code renamed from <old ID>}
   * @throws io.github.testotter.model.TestotterException {@code TOE-908} if a test file cannot be
   *     written, {@code TOE-103} if a lock file cannot be written
   */
  public List<ClauseResult> migrate(
      final Plan plan, final ProjectSnapshot snapshot, final Supplier<ProjectSnapshot> reload) {
    final Map<GenerationUnit, Map<PlannedRename, DiscoveredTest>> renamed = new LinkedHashMap<>();
    for (final GenerationUnit unit : plan.units()) {
      final Map<PlannedRename, DiscoveredTest> tests = new LinkedHashMap<>();
      for (final PlannedRename rename : unit.renames()) {
        test(snapshot, unit, rename).ifPresent(test -> tests.put(rename, test));
      }
      if (!tests.isEmpty()) {
        renamed.put(unit, tests);
      }
    }
    if (renamed.isEmpty()) {
      return List.of();
    }
    renamed.values().forEach(tests -> tests.forEach(this::rewrite));
    final ProjectSnapshot current = reload.get();
    final List<ClauseResult> results = new ArrayList<>();
    renamed.forEach((unit, tests) -> {
      final LockFile lock = current.locks().get(unit.specPath());
      if (lock == null) {
        return;
      }
      final Map<ClauseId, LockEntry> entries = new LinkedHashMap<>(lock.clauses());
      tests.forEach((rename, test) -> {
        final LockEntry old = entries.remove(rename.from());
        if (old != null) {
          entries.put(
              rename.to(),
              RenameMigration.migrated(old, rename.from(), current.testHashes().get(test.id())));
          results.add(
              new ClauseResult(
                  unit.specPath(),
                  rename.to(),
                  ClauseStatus.ACCEPTED,
                  Optional.of("renamed from " + rename.from())));
        }
      });
      final DiscoveredTest first = tests.values().iterator().next();
      store.write(
          LockFile.of(
              unit.specPath(),
              lock.testClass(),
              current.fixtureHashes().get(first.file()),
              entries));
    });
    return List.copyOf(results);
  }

  private void rewrite(final PlannedRename rename, final DiscoveredTest test) {
    try {
      RenameMigration.rewrite(language, test, rename.to());
    } catch (UncheckedIOException e) {
      throw GenerateErrors.unwritable(test.file().toString().replace('\\', '/'), e);
    }
  }

  /** The managed test of a rename's old clause ID. */
  private static Optional<DiscoveredTest> test(
      final ProjectSnapshot snapshot, final GenerationUnit unit, final PlannedRename rename) {
    return snapshot.discovery().tests().stream()
        .filter(DiscoveredTest::managed)
        .filter(test -> test.specPath().filter(unit.specPath()::equals).isPresent())
        .filter(test -> test.clause().filter(rename.from()::equals).isPresent())
        .findFirst();
  }
}
