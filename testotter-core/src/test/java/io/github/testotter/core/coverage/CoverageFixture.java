package io.github.testotter.core.coverage;

import io.github.testotter.core.spec.FrontMatterParser;
import io.github.testotter.core.spec.FrontMatterResult;
import io.github.testotter.core.spec.SpecFile;
import io.github.testotter.core.spec.SpecParser;
import io.github.testotter.core.verify.ClauseVerdict;
import io.github.testotter.core.verify.VerifyResult;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.TestStatus;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Specs, verdicts and test results for the coverage tests. */
final class CoverageFixture {

  static final String SPEC = "specs/payment/refund.md";
  static final String CLASS = "com.acme.payment.RefundServiceSpecTest";

  private CoverageFixture() {}

  /** Parses a spec with one clause per ID; the first clause has a prose line. */
  static Spec spec(final String path, final List<String> ids) {
    final List<String> lines =
        new ArrayList<>(
            List.of(
                "---",
                "testotter: 1",
                "level: unit",
                "subject: com.acme.RefundService",
                "---",
                "# Refunds"));
    for (int i = 0; i < ids.size(); i++) {
      lines.add("");
      lines.add("## " + ids.get(i) + " Clause " + (i + 1));
      if (i == 0) {
        lines.add("Refunds go back to the original payment method.");
      }
      lines.addAll(
          List.of(
              "- Given an order", "- When a refund is requested", "- Then the amount is refunded"));
    }
    final String source = String.join("\n", lines) + "\n";
    final FrontMatterResult frontMatter = FrontMatterParser.parse(source).orElseThrow();
    return SpecParser.parse(new SpecFile(path, Path.of(path), source, frontMatter))
        .spec()
        .orElseThrow();
  }

  static String test(final String method) {
    return CLASS + "#" + method;
  }

  static ClauseVerdict verdict(final String id, final VerifyState state, final String... tests) {
    final List<String> ids = new ArrayList<>();
    for (final String test : tests) {
      ids.add(test(test));
    }
    return new ClauseVerdict(SPEC, new ClauseId(id), state, ids, Optional.empty());
  }

  /** Computes the coverage of one clause {@code REFUND-001}. */
  static ClauseCoverage single(
      final ClauseVerdict verdict,
      final Map<String, TestStatus> statuses,
      final Set<String> strong) {
    final CoverageReport report =
        CoverageEngine.compute(
            new CoverageInput(
                List.of(spec(SPEC, List.of(verdict.clause().value()))),
                new VerifyResult(List.of(verdict), List.of(), List.of()),
                new TestResults(statuses, List.of()),
                strong,
                Map.of(),
                Map.of()));
    return report.clauses().getFirst();
  }
}
