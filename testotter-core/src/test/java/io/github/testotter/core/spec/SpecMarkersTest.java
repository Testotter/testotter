package io.github.testotter.core.spec;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.LineRole;
import io.github.testotter.model.Pending;
import java.nio.file.Path;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** Rename and pending markers inside clauses (LLD §5.3). */
class SpecMarkersTest {

  private static final String FRONT = "---\ntestotter: 1\nlevel: unit\nsubject: A\n---\n";

  private static ParsedSpec parse(final String text) {
    final FrontMatterResult frontMatter = FrontMatterParser.parse(text).orElseThrow();
    return SpecParser.parse(new SpecFile("specs/a.md", Path.of("a.md"), text, frontMatter));
  }

  @Test
  void markersAreReadAnywhereInTheClause() {
    final ParsedSpec spec =
        parse(
            FRONT
                + "## AB-001 First\n"
                + "Then one <!-- testotter:renamed-from OLD-001 -->\n"
                + "> <!-- testotter:pending ticket=\"PAY 1\" until=2027-02-01 -->\n");

    final Clause clause = spec.clauses().get(0);
    assertThat(clause.renamedFrom()).contains(new ClauseId("OLD-001"));
    assertThat(clause.pending()).contains(new Pending("PAY 1", LocalDate.of(2027, 2, 1)));
    assertThat(clause.steps().get(0).text()).isEqualTo("one");
    assertThat(clause.lineRoles()).containsEntry(7, LineRole.THEN).containsEntry(8, LineRole.NOTE);
    assertThat(spec.markerErrors()).isEmpty();
  }

  @Test
  void anEmptyPendingTicketIsLeftToLint() {
    final ParsedSpec spec =
        parse(FRONT + "## AB-001 First\n<!-- testotter:pending ticket= until=2027-02-01 -->\n");

    assertThat(spec.clauses().get(0).pending()).contains(new Pending("", LocalDate.of(2027, 2, 1)));
  }

  @Test
  void malformedUnknownAndRepeatedMarkersAreErrors() {
    final ParsedSpec spec =
        parse(
            FRONT
                + "## AB-001 First\n"
                + "<!-- testotter:renamed-from not-an-id -->\n"
                + "<!-- testotter:renamed-from OLD-001 -->\n"
                + "<!-- testotter:renamed-from OLD-002 -->\n"
                + "<!-- testotter:pending ticket=PAY-1 until=31.01.2027 -->\n"
                + "<!-- testotter:pending ticket=PAY-1 until=2027-01-31 -->\n"
                + "## AB-002 Second\n"
                + "<!-- testotter:pending ticket=PAY-1 -->\n"
                + "<!-- testotter:skip -->\n"
                + "## AB-003 Third\n"
                + "<!-- testotter:pending ticket=PAY-1 until=2027-01-31 owner=ana -->\n"
                + "## AB-004 Fourth\n"
                + "<!-- testotter:pending ticket=PAY-1 until=2027-01-31 later -->\n");

    assertThat(spec.markerErrors())
        .extracting(MarkerError::line, MarkerError::marker)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(7, "renamed-from"),
            org.assertj.core.groups.Tuple.tuple(9, "renamed-from"),
            org.assertj.core.groups.Tuple.tuple(10, "pending"),
            org.assertj.core.groups.Tuple.tuple(11, "pending"),
            org.assertj.core.groups.Tuple.tuple(13, "pending"),
            org.assertj.core.groups.Tuple.tuple(14, "skip"),
            org.assertj.core.groups.Tuple.tuple(16, "pending"),
            org.assertj.core.groups.Tuple.tuple(18, "pending"));
    assertThat(spec.clauses().get(0).renamedFrom()).contains(new ClauseId("OLD-001"));
    assertThat(spec.clauses().get(0).pending()).isEmpty();
  }
}
