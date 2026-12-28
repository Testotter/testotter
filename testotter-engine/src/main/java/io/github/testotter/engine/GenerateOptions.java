package io.github.testotter.engine;

import io.github.testotter.model.ClauseId;
import java.util.List;

/**
 * Options of {@link TestotterEngine#generate} (LLD §10, §27).
 *
 * @param specs only these specs, project-relative with {@code /}; empty for every spec
 * @param clauses only these clauses; empty for every clause of the selected specs
 * @param force regenerate clauses that are up to date
 * @param tdd generate red tests for pending clauses (LLD §10.5)
 * @param strict ambiguous, failed and blocked clauses and budget skips fail the result
 * @param dryRun plan and render the prompts, write only the report
 * @param debugPrompts keep every prompt under {@code build/testotter/generate/prompts}
 */
public record GenerateOptions(
    List<String> specs,
    List<ClauseId> clauses,
    boolean force,
    boolean tdd,
    boolean strict,
    boolean dryRun,
    boolean debugPrompts) {

  /** Copies the lists. */
  public GenerateOptions {
    specs = List.copyOf(specs);
    clauses = List.copyOf(clauses);
  }
}
