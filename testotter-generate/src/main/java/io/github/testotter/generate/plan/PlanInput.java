package io.github.testotter.generate.plan;

import io.github.testotter.core.verify.VerifyInput;
import io.github.testotter.model.ClauseId;
import java.util.List;
import java.util.Objects;

/**
 * What the planner reads (LLD §10.1).
 *
 * @param verify the verifier input of the project, run by the planner in memory
 * @param specs the {@code --spec} filter: spec paths relative to the project with {@code /}; empty
 *     selects every spec
 * @param clauses the {@code --clause} filter; empty selects every clause
 * @param force {@code --force}: regenerate clauses whose test was edited by hand
 * @param tdd {@code --tdd}: generate pending clauses that have no test yet
 */
public record PlanInput(
    VerifyInput verify, List<String> specs, List<ClauseId> clauses, boolean force, boolean tdd) {
  /** Rejects missing components and copies the collections. */
  public PlanInput {
    Objects.requireNonNull(verify, "verify");
    specs = List.copyOf(specs);
    clauses = List.copyOf(clauses);
  }
}
