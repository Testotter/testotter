package io.github.testotter.core.coverage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Reading {@code coverage.json} back (LLD §11.3, §23.6). */
class CoverageJsonReaderTest {

  static final String CLAUSE =
      """
      {"id": "REFUND-001", "level": "L2", "state": "IN_SYNC",
       "tests": [{"test": "A#m", "file": null}], "result": "PASSED",
       "assertedThenLines": [3], "lines": {"1": "HEADING", "3": "THEN"}}\
      """;

  static String document(final String clause) {
    return "{\"testotterCoverage\": 1, \"specs\": [{\"path\": \"specs/a.md\", \"clauses\": ["
        + clause
        + "]}]}";
  }

  @Test
  void aWrittenReportReadsBackEqual() {
    final CoverageReport report = CoberturaFixture.report(CoberturaFixture.specs(""));

    assertThat(CoverageJson.read(CoverageJson.toJson(report))).isEqualTo(report);
  }

  @Test
  void aClauseReadsWithEveryField() {
    final ClauseCoverage clause = CoverageJson.read(document(CLAUSE)).clauses().getFirst();

    assertThat(clause.spec()).isEqualTo("specs/a.md");
    assertThat(clause.tests()).containsExactly(new CoveredTest("A#m", java.util.Optional.empty()));
    assertThat(clause.result()).contains(RunResult.PASSED);
    assertThat(clause.assertedThenLines()).containsExactly(3);
    assertThat(clause.lines()).containsKeys(1, 3);
  }

  @Test
  void anEmptyReportReadsBack() {
    assertThat(CoverageJson.read(CoverageJson.toJson(new CoverageReport(List.of()))).clauses())
        .isEmpty();
  }

  @Test
  void aClauseWithoutTestHasNoResult() {
    final String clause =
        CLAUSE.replace("{\"test\": \"A#m\", \"file\": null}", "").replace("\"PASSED\"", "null");

    assertThat(CoverageJson.read(document(clause)).clauses().getFirst().result()).isEmpty();
  }
}
