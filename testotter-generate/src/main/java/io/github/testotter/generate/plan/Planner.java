package io.github.testotter.generate.plan;

import io.github.testotter.core.verify.CurrentSpec;
import io.github.testotter.core.verify.Verifier;
import io.github.testotter.core.verify.VerifyResult;
import io.github.testotter.spi.generate.ClauseResult;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Selects the clauses a generation run handles and groups them by spec (LLD §10.1).
 *
 * <p>The planner runs the verifier in memory and selects {@code MISSING_TEST}, {@code SPEC_CHANGED}
 * and {@code INPUTS_CHANGED} clauses; {@code TEST_EDITED} only with {@code --force} and a {@code
 * PENDING} clause without a test only with {@code --tdd} (both otherwise skipped with a reason);
 * {@code DUPLICATE_TEST} is skipped. {@code CLAUSE_REMOVED} tests and {@code RENAME_PENDING}
 * clauses become removals and renames, handled without an agent call.
 */
public final class Planner {

  private Planner() {}

  /**
   * Plans a generation run.
   *
   * @param input the project and the request options
   * @return the units by spec path and the skipped clauses
   * @throws io.github.testotter.model.TestotterException {@code TOE-901} if {@code --spec} names a
   *     spec that does not exist or does not parse, or {@code --clause} a clause that no selected
   *     spec has
   */
  public static Plan plan(final PlanInput input) {
    final PlanFilter filter = new PlanFilter(input);
    final Map<String, CurrentSpec> specs = filter.selectedSpecs();
    final VerifyResult result = Verifier.verify(input.verify());
    filter.checkClauses(specs, result);
    final List<GenerationUnit> units = new ArrayList<>();
    final List<ClauseResult> skipped = new ArrayList<>();
    for (final CurrentSpec spec : specs.values()) {
      new SpecPlanner(input, filter, spec, result, skipped).unit().ifPresent(units::add);
    }
    skipped.sort(
        Comparator.comparing(ClauseResult::specPath).thenComparing(skip -> skip.clause().value()));
    return new Plan(units, skipped);
  }
}
