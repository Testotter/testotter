package io.github.testotter.spi.generate;

import io.github.testotter.model.ClauseId;
import java.util.List;

/**
 * Options of a generation operation (LLD §10.1, §16.4, §27).
 *
 * @param specs spec path filter; empty for all specs
 * @param clauses clause filter; empty for all clauses
 * @param force also regenerate {@code TEST_EDITED} clauses
 * @param tdd TDD mode: pending clauses may be generated red (LLD §5.5)
 * @param strict fail on ambiguous or failed clauses
 * @param dryRun plan only, call no agent and write no managed file
 * @param debugPrompts also write each prompt and response under {@code
 *     build/testotter/generate/prompts/} (LLD §10.7)
 */
public record GenerateRequest(
    List<String> specs,
    List<ClauseId> clauses,
    boolean force,
    boolean tdd,
    boolean strict,
    boolean dryRun,
    boolean debugPrompts) {
  /** Rejects missing components and copies the collections. */
  public GenerateRequest {
    specs = List.copyOf(specs);
    clauses = List.copyOf(clauses);
  }
}
