package io.github.testotter.spi.generate;

import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.report.ReportDocument;
import java.util.List;
import java.util.Objects;

/**
 * Outcome of a generation operation (LLD §10.7).
 *
 * @param clauses one result per planned clause
 * @param usage the total usage of all agent calls
 * @param report the {@code report.json} document, which the engine publishes as {@link
 *     io.github.testotter.spi.report.ReportKind#GENERATE}
 */
public record GenerateResult(List<ClauseResult> clauses, Usage usage, ReportDocument report) {

  /** Copies the results and rejects missing components. */
  public GenerateResult {
    clauses = List.copyOf(clauses);
    Objects.requireNonNull(usage, "usage");
    Objects.requireNonNull(report, "report");
  }
}
