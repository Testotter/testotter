package io.github.testotter.core.spec;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.Clause;
import io.github.testotter.model.LineRole;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tables, HTML and other Markdown blocks inside clauses (LLD §5.3). */
class SpecBlocksTest {

  private static final String FRONT = "---\ntestotter: 1\nlevel: unit\nsubject: A\n---\n";

  private static ParsedSpec parse(final String text) {
    final FrontMatterResult frontMatter = FrontMatterParser.parse(text).orElseThrow();
    return SpecParser.parse(new SpecFile("specs/a.md", Path.of("a.md"), text, frontMatter));
  }

  @Test
  void otherHtmlAndBlankClausesGetNoSteps() {
    final ParsedSpec spec = parse(FRONT + "## AB-001 Empty\n\n<div>\nhtml\n</div>\n");

    final Clause clause = spec.clauses().get(0);
    assertThat(clause.steps()).isEmpty();
    assertThat(clause.table()).isEmpty();
    assertThat(clause.lineRoles().values())
        .containsExactly(LineRole.HEADING, LineRole.PROSE, LineRole.PROSE, LineRole.PROSE);
  }

  @Test
  void linesOutsideAnyBlockAreProseNotSteps() {
    final ParsedSpec spec =
        parse(FRONT + "## AB-001 First\nThen one\n\n***\n\n[docs]: https://example.org\n");

    final Clause clause = spec.clauses().get(0);
    assertThat(clause.steps()).hasSize(1);
    assertThat(clause.lineRoles())
        .containsEntry(9, LineRole.PROSE)
        .containsEntry(11, LineRole.PROSE);
  }

  @Test
  void tablesOutsideTheClauseAreNotItsTableAndCellsDropMarkup() {
    final ParsedSpec spec =
        parse(
            FRONT
                + "| intro |\n|---|\n| x |\n"
                + "## AB-001 No table\nThen one\n"
                + "## AB-002 Table\n| `code` | *em* |\n|---|---|\n| a \\| b | **c** |\n");

    assertThat(spec.clauses().get(0).table()).isEmpty();
    assertThat(spec.clauses().get(1).table())
        .hasValueSatisfying(table -> {
          assertThat(table.header()).containsExactly("code", "em");
          assertThat(table.rows()).containsExactly(List.of("a | b", "c"));
          assertThat(table.firstLine()).isEqualTo(12);
        });
  }

  @Test
  void aKeywordMustBeAWholeWord() {
    final ParsedSpec spec =
        parse(FRONT + "## AB-001 First\nGiven-like prose\nThen, done\nAndrew agrees\n");

    assertThat(spec.clauses().get(0).steps())
        .extracting(io.github.testotter.model.Step::kind)
        .containsExactly(
            io.github.testotter.model.StepKind.PROSE,
            io.github.testotter.model.StepKind.THEN,
            io.github.testotter.model.StepKind.PROSE);
  }
}
