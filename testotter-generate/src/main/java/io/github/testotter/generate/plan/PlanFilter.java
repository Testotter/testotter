package io.github.testotter.generate.plan;

import io.github.testotter.core.verify.CurrentSpec;
import io.github.testotter.core.verify.TestVerdict;
import io.github.testotter.core.verify.VerifyResult;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.generate.GenerateErrors;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** The {@code --spec} and {@code --clause} filters of a plan (LLD §10.1). */
final class PlanFilter {

  private final PlanInput input;

  PlanFilter(final PlanInput input) {
    this.input = input;
  }

  /** The specs of the {@code --spec} filter, by path; every spec if it is empty. */
  Map<String, CurrentSpec> selectedSpecs() {
    final Map<String, CurrentSpec> all = new TreeMap<>();
    input.verify().specs().forEach(spec -> all.put(spec.path(), spec));
    if (input.specs().isEmpty()) {
      return all;
    }
    final Map<String, CurrentSpec> selected = new TreeMap<>();
    for (final String path : input.specs()) {
      final CurrentSpec spec = all.get(path);
      if (spec == null) {
        throw GenerateErrors.invalidRequest(
            "--spec " + path + " is not a spec of the project, or it does not parse");
      }
      selected.put(path, spec);
    }
    return selected;
  }

  /**
   * Checks that every {@code --clause} entry is a clause, old ID or removed clause of the specs.
   */
  void checkClauses(final Map<String, CurrentSpec> specs, final VerifyResult result) {
    final Set<ClauseId> known = new HashSet<>();
    for (final CurrentSpec spec : specs.values()) {
      for (final Clause clause : spec.spec().clauses()) {
        known.add(clause.id());
        clause.renamedFrom().ifPresent(known::add);
      }
    }
    for (final TestVerdict test : result.tests()) {
      if (isRemoval(test) && specs.containsKey(test.spec().orElseThrow())) {
        known.add(test.clause().orElseThrow());
      }
    }
    for (final ClauseId clause : input.clauses()) {
      if (!known.contains(clause)) {
        throw GenerateErrors.invalidRequest(
            "--clause " + clause.value() + " is not a clause of the selected specs");
      }
    }
  }

  /** Whether the {@code --clause} filter selects a clause ID. */
  boolean selects(final ClauseId clause) {
    return input.clauses().isEmpty() || input.clauses().contains(clause);
  }

  /**
   * Whether a test verdict is the test of a removed clause; it always names its spec and clause.
   */
  static boolean isRemoval(final TestVerdict test) {
    return test.state() == VerifyState.CLAUSE_REMOVED;
  }
}
