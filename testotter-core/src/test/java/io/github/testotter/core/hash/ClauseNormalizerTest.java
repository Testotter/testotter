package io.github.testotter.core.hash;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.spec.FrontMatterParser;
import io.github.testotter.core.spec.SpecFile;
import io.github.testotter.core.spec.SpecParser;
import io.github.testotter.model.Clause;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * {@code clauseHash} ignores formatting and markers but not content (LLD §5.4, T1.3). Fixtures are
 * in {@code src/test/resources/hash}: {@code same-*} must hash like {@code base}, {@code diff-*}
 * must not.
 */
class ClauseNormalizerTest {

  private static String text(final String name) throws IOException {
    try (InputStream in = ClauseNormalizerTest.class.getResourceAsStream("/hash/" + name + ".md")) {
      assertThat(in).as(name).isNotNull();
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private static Clause clause(final String text) {
    final SpecFile file =
        new SpecFile(
            "specs/a.md", Path.of("a.md"), text, FrontMatterParser.parse(text).orElseThrow());
    return SpecParser.parse(file).clauses().get(0);
  }

  private static String hash(final String name) throws IOException {
    final String text = text(name);
    return ClauseNormalizer.clauseHash(text, clause(text));
  }

  private static String normalize(final String name) throws IOException {
    final String text = text(name);
    return ClauseNormalizer.normalize(text, clause(text));
  }

  @Test
  void normalizesToTitleStepsAndRebuiltRows() throws IOException {
    assertThat(normalize("base"))
        .isEqualTo(
            """
            Refund amount validation
            given a captured payment of 100 EUR
            when a refund of `amount` EUR is requested
            then the result is `result`
            |amount|result|
            |0|INVALID_AMOUNT|
            |101|EXCEEDS_REFUNDABLE|\
            """);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "same-whitespace",
        "same-list-marker",
        "same-blank-lines",
        "same-table-alignment",
        "same-markers-and-id"
      })
  void formattingChangesKeepTheHash(final String name) throws IOException {
    assertThat(hash(name)).isEqualTo(hash("base"));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"diff-number", "diff-word", "diff-step-order", "diff-table-value", "diff-title"})
  void contentChangesChangeTheHash(final String name) throws IOException {
    assertThat(hash(name)).isNotEqualTo(hash("base"));
  }

  @Test
  void escapedPipesStayInsideTheirCell() throws IOException {
    assertThat(normalize("pipes")).isEqualTo("Pipes\n|a|b|\n|x \\| y|z \\||");
  }

  @Test
  void proseAndCodeLinesKeepTheirKeywordCase() throws IOException {
    assertThat(normalize("prose-and-code"))
        .isEqualTo("Prose\nthen one\nGiven-like prose\n```\nThen code\n```");
  }
}
