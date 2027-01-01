package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.UNIT;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class Tol016Test {

  private static final String SPEC =
      UNIT
          + """
          ## REFUND-001 Full refund
          - Then all is refunded

          ## REFUND-002 Partial refund
          - Then part is refunded

          ## REFUND-003 Full-refund
          - Then all is refunded again
          """;

  /** Names like the Java adapter's for these titles: without spaces and hyphens, in lower case. */
  private static final TestMethodLookup NAMES =
      spec -> {
        final Map<ClauseId, String> names = new LinkedHashMap<>();
        for (final Clause clause : spec.clauses()) {
          names.put(clause.id(), clause.title().replaceAll("[ -]", "").toLowerCase(Locale.ROOT));
        }
        return names;
      };

  private final LintRule rule = new Tol016DuplicateMethodName();

  private static List<LintFinding> lint(final TestMethodLookup names, final ParsedSpec spec) {
    final LintFixture.Stubs stubs = new LintFixture.Stubs();
    return new Tol016DuplicateMethodName()
        .check(
            new SpecSet(List.of(spec)),
            new LintContext(stubs, stubs, id -> true, s -> Optional.empty(), names));
  }

  @Test
  void reportsTheLaterClauseWhoseNameIsTaken() {
    assertThat(lint(NAMES, spec(SPEC)))
        .extracting(
            LintFinding::ruleId, LintFinding::line, LintFinding::severity, LintFinding::message)
        .containsExactly(
            tuple(
                "TOL016",
                12,
                Severity.ERROR,
                "test method name fullrefund of REFUND-003 is also the name of REFUND-001 (line 6);"
                    + " give the clauses different titles"));
  }

  @Test
  void distinctNamesPass() {
    assertThat(
            lint(
                NAMES,
                spec(
                    UNIT
                        + "## REFUND-001 Full refund\n- Then a\n\n## REFUND-002 Partial\n- Then b\n")))
        .isEmpty();
  }

  @Test
  void adaptersWithoutNamesInvalidSpecsAndRepeatedIdsPass() {
    assertThat(lint(TestMethodLookup.NONE, spec(SPEC))).isEmpty();
    assertThat(
            lint(
                NAMES,
                spec(
                    "---\ntestotter: 1\n---\n## REFUND-001 A\n- Then a\n## REFUND-002 A\n- Then b\n")))
        .isEmpty();
    assertThat(lint(NAMES, spec(UNIT + "## REFUND-001 A\n- Then a\n\n## REFUND-001 A\n- Then b\n")))
        .as("a repeated ID is TOL002")
        .isEmpty();
  }

  @Test
  void isABuiltInErrorRule() {
    assertThat(rule.id()).isEqualTo("TOL016");
    assertThat(rule.severity()).isEqualTo(Severity.ERROR);
    assertThat(Rules.builtIn()).extracting(LintRule::id).contains("TOL016");
  }
}
