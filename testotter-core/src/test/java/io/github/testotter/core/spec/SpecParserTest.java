package io.github.testotter.core.spec;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Clause boundaries, headings and front matter interplay (LLD §5.3). */
class SpecParserTest {

  private static final String FRONT = "---\ntestotter: 1\nlevel: unit\nsubject: A\n---\n";

  private static ParsedSpec parse(final String text) {
    final FrontMatterResult frontMatter = FrontMatterParser.parse(text).orElseThrow();
    return SpecParser.parse(new SpecFile("specs/a.md", Path.of("a.md"), text, frontMatter));
  }

  @Test
  void aLevelOneHeadingEndsAClause() {
    final ParsedSpec spec =
        parse(FRONT + "## AB-001 First\nThen one\n\n# Appendix\nThen not a step\n");

    assertThat(spec.clauses())
        .singleElement()
        .satisfies(clause -> {
          assertThat(clause.steps()).hasSize(1);
          assertThat(clause.range().endLine()).isEqualTo(7);
        });
  }

  @Test
  void setextAndClosedAtxHeadingsAreClauseHeadings() {
    final ParsedSpec spec =
        parse(
            FRONT
                + "AB-001 Setext heading\n------------\nThen one\n## AB-002 Closed ##\nThen two\n");

    assertThat(spec.clauses())
        .extracting(Clause::id, Clause::title)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(new ClauseId("AB-001"), "Setext heading"),
            org.assertj.core.groups.Tuple.tuple(new ClauseId("AB-002"), "Closed"));
  }

  @Test
  void headingsWithoutAValidIdAreReportedAndEndTheClause() {
    final ParsedSpec spec =
        parse(FRONT + "## AB-001 First\nThen one\n## a-002 lower case\nThen two\n## AB-003\n");

    assertThat(spec.clauses()).singleElement().satisfies(c -> assertThat(c.steps()).hasSize(1));
    assertThat(spec.unidentifiedHeadings())
        .containsExactly(
            new UnidentifiedHeading(8, "a-002 lower case"), new UnidentifiedHeading(10, "AB-003"));
  }

  @Test
  void textBeforeTheFirstClauseIsNotPartOfAnyClause() {
    final ParsedSpec spec = parse(FRONT + "# Title\nGiven an intro\n## AB-001 First\nThen one\n");

    assertThat(spec.clauses()).singleElement().satisfies(c -> assertThat(c.steps()).hasSize(1));
  }

  @Test
  void crLfAndBlankFrontMatterKeepLineNumbers() {
    final ParsedSpec spec = parse(FRONT.replace("\n", "\r\n") + "## AB-001 First\r\nThen one\r\n");

    assertThat(spec.clauses().get(0).steps().get(0).line()).isEqualTo(7);
  }

  @Test
  void invalidFrontMatterStillParsesClausesButHasNoSpec() {
    final ParsedSpec spec = parse("---\ntestotter: 1\n---\n## AB-001 First\nThen one\n");

    assertThat(spec.frontMatter()).isInstanceOf(FrontMatterResult.Invalid.class);
    assertThat(spec.clauses()).hasSize(1);
    assertThat(spec.spec()).isEmpty();
  }

  @Test
  void specCarriesFrontMatterValues() {
    final ParsedSpec spec = parse(FRONT + "## AB-001 First\nThen one\n");

    assertThat(spec.spec())
        .hasValueSatisfying(s -> {
          assertThat(s.path()).isEqualTo(Path.of("specs/a.md"));
          assertThat(s.subject()).contains("A");
          assertThat(s.clauses()).hasSize(1);
        });
    assertThat(spec.markerErrors()).isEqualTo(List.of());
  }
}
