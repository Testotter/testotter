package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.UNIT;
import static io.github.testotter.core.lint.LintFixture.lint;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class Tol012Test {

  private static final String SPEC =
      UNIT + "## REFUND-011 New\nThen a\n<!-- testotter:renamed-from REFUND-001 -->\n";

  private final LintRule rule = new Tol012CompletedRename();

  @Test
  void pendingMigrationPasses() {
    assertThat(lint(rule, new LintFixture.Stubs().lockEntry("REFUND-001"), spec(SPEC))).isEmpty();
  }

  @Test
  void reportsCompletedMigration() {
    assertThat(
            lint(rule, new LintFixture.Stubs().lockEntry("REFUND-011", "REFUND-001"), spec(SPEC)))
        .extracting(LintFinding::line, LintFinding::severity, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                8,
                Severity.WARN,
                "rename from REFUND-001 is complete; remove the renamed-from marker"));
  }

  @Test
  void theFixDeletesAMarkerOnlyLine() {
    assertThat(
            lint(rule, new LintFixture.Stubs().lockEntry("REFUND-011", "REFUND-001"), spec(SPEC)))
        .extracting(LintFinding::fix)
        .containsExactly(Optional.of(new Fix(8, Optional.empty())));
  }

  @Test
  void theFixKeepsOtherMarkersOnTheLine() {
    final String spec =
        UNIT
            + "## REFUND-011 New\nThen a\n<!-- testotter:pending ticket=PAY-2 until=2027-02-01 -->"
            + " <!-- testotter:renamed-from REFUND-001 -->  \n";

    assertThat(
            lint(rule, new LintFixture.Stubs().lockEntry("REFUND-011", "REFUND-001"), spec(spec)))
        .extracting(LintFinding::fix)
        .containsExactly(
            Optional.of(
                new Fix(
                    8, Optional.of("<!-- testotter:pending ticket=PAY-2 until=2027-02-01 -->"))));
  }
}
