package io.github.testotter.generate.plan;

import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.verify.ClauseVerdict;
import io.github.testotter.core.verify.CurrentSpec;
import io.github.testotter.core.verify.TestVerdict;
import io.github.testotter.core.verify.VerifyResult;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.Clause;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Plans the unit of one spec (LLD §10.1). */
final class SpecPlanner {

  private final PlanInput input;
  private final PlanFilter filter;
  private final CurrentSpec spec;
  private final VerifyResult result;
  private final List<ClauseResult> skipped;
  private final Map<String, DiscoveredTest> tests = new LinkedHashMap<>();

  SpecPlanner(
      final PlanInput input,
      final PlanFilter filter,
      final CurrentSpec spec,
      final VerifyResult result,
      final List<ClauseResult> skipped) {
    this.input = input;
    this.filter = filter;
    this.spec = spec;
    this.result = result;
    this.skipped = skipped;
    input.verify().tests().forEach(test -> tests.putIfAbsent(test.id(), test));
  }

  /** The unit of the spec, or empty if it has no work; skipped clauses go to the shared list. */
  Optional<GenerationUnit> unit() {
    final List<PlannedClause> targets = new ArrayList<>();
    final List<PlannedRename> renames = new ArrayList<>();
    for (final ClauseVerdict verdict : result.clauses()) {
      if (verdict.spec().equals(spec.path())) {
        final Clause clause = clause(verdict);
        if (verdict.state() == VerifyState.RENAME_PENDING) {
          rename(clause).ifPresent(renames::add);
        } else if (filter.selects(clause.id())) {
          target(verdict, clause).ifPresent(targets::add);
        }
      }
    }
    final List<PlannedRemoval> removals = removals();
    if (targets.isEmpty() && removals.isEmpty() && renames.isEmpty()) {
      return Optional.empty();
    }
    targets.sort(Comparator.comparing(target -> target.clause().id().value()));
    renames.sort(Comparator.comparing(rename -> rename.to().value()));
    return Optional.of(
        new GenerationUnit(spec.path(), spec.spec(), targets, removals, renames, existingClass()));
  }

  private Clause clause(final ClauseVerdict verdict) {
    return spec.spec().clauses().stream()
        .filter(clause -> clause.id().equals(verdict.clause()))
        .findFirst()
        .orElseThrow();
  }

  private Optional<PlannedRename> rename(final Clause clause) {
    return clause
        .renamedFrom()
        .filter(from -> filter.selects(clause.id()) || filter.selects(from))
        .map(from -> new PlannedRename(from, clause.id()));
  }

  private List<PlannedRemoval> removals() {
    final List<PlannedRemoval> removals = new ArrayList<>();
    for (final TestVerdict test : result.tests()) {
      if (PlanFilter.isRemoval(test)
          && test.spec().orElseThrow().equals(spec.path())
          && filter.selects(test.clause().orElseThrow())) {
        removals.add(new PlannedRemoval(test.clause().orElseThrow(), tests.get(test.test())));
      }
    }
    removals.sort(
        Comparator.comparing((PlannedRemoval removal) -> removal.clause().value())
            .thenComparing(removal -> removal.test().id()));
    return removals;
  }

  /** The clause to generate for a verdict, or empty if it is in sync or skipped. */
  private Optional<PlannedClause> target(final ClauseVerdict verdict, final Clause clause) {
    final Optional<DiscoveredTest> test = verdict.tests().stream().findFirst().map(tests::get);
    final PlannedClause planned =
        new PlannedClause(clause, verdict.state(), test, verdict.pending());
    return switch (verdict.state()) {
      case MISSING_TEST, SPEC_CHANGED, INPUTS_CHANGED -> Optional.of(planned);
      case TEST_EDITED ->
          input.force()
              ? Optional.of(planned)
              : skip(verdict, "the test was edited by hand; --force regenerates it");
      case PENDING -> pending(verdict, planned);
      case DUPLICATE_TEST ->
          skip(
              verdict,
              "several managed tests claim the clause: " + String.join(", ", verdict.tests()));
      default -> Optional.empty();
    };
  }

  /** A pending clause: in sync with its pending test, else generated only with {@code --tdd}. */
  private Optional<PlannedClause> pending(
      final ClauseVerdict verdict, final PlannedClause planned) {
    if (planned.test().isPresent()) {
      return Optional.empty();
    }
    return input.tdd()
        ? Optional.of(planned)
        : skip(verdict, "the clause is pending; --tdd generates a failing test for it");
  }

  private Optional<PlannedClause> skip(final ClauseVerdict verdict, final String reason) {
    skipped.add(
        new ClauseResult(
            verdict.spec(), verdict.clause(), ClauseStatus.SKIPPED, Optional.of(reason)));
    return Optional.empty();
  }

  /**
   * The file of the spec's managed test class: the class named by the lock file, else the first in
   * discovery order, as the verifier picks it (LLD §12.2).
   */
  private Optional<Path> existingClass() {
    final Map<String, Path> classes = new LinkedHashMap<>();
    for (final DiscoveredTest test : tests.values()) {
      if (test.managed() && test.specPath().equals(Optional.of(spec.path()))) {
        classes.putIfAbsent(topLevelClass(test.id()), test.file());
      }
    }
    return Optional.ofNullable(input.verify().locks().get(spec.path()))
        .map(LockFile::testClass)
        .map(classes::get)
        .or(() -> classes.values().stream().findFirst());
  }

  private static String topLevelClass(final String testId) {
    final String type = testId.split("#", 2)[0];
    final int nested = type.indexOf('$');
    return nested < 0 ? type : type.substring(0, nested);
  }
}
