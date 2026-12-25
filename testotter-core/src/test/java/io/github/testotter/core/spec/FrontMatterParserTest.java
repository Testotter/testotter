package io.github.testotter.core.spec;

import static io.github.testotter.core.spec.Results.errors;
import static io.github.testotter.core.spec.Results.parsed;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.testotter.core.spec.FrontMatterError.Kind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Front matter delimiters, encoding, YAML syntax and which files are specs. */
class FrontMatterParserTest {

  @Test
  void reportsTheBodyLine() {
    final FrontMatterResult result =
        FrontMatterParser.parse("---\ntestotter: 1\nlevel: unit\nsubject: A\n---\n## A-001\n")
            .orElseThrow();

    assertThat(result.bodyLine()).isEqualTo(6);
  }

  @Test
  void acceptsByteOrderMarkCrLfAndTrailingSpaces() {
    final FrontMatter frontMatter =
        parsed("\uFEFF---  \r\ntestotter: 1\r\nlevel: unit\r\nsubject: A\r\n---\r\n");

    assertThat(frontMatter.subject()).contains("A");
    assertThat(frontMatter.keyLines()).containsEntry("subject", 4);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "# README\n",
        " ---\ntestotter: 1\n---\n",
        "---\ntitle: Notes\n---\n",
        "---\n- testotter\n---\n",
        "---\n---\n",
        "---\ntitle: [unclosed\n---\n",
        "---\ntitle: draft\n"
      })
  void filesWithoutTheTestotterKeyAreNotSpecs(final String text) {
    assertThat(FrontMatterParser.parse(text)).isEmpty();
  }

  @Test
  void unterminatedFrontMatterOfASpecIsAnError() {
    final FrontMatterResult result =
        FrontMatterParser.parse("---\ntestotter: 1\nlevel: unit\n").orElseThrow();

    assertThat(result).isInstanceOf(FrontMatterResult.Invalid.class);
    assertThat(((FrontMatterResult.Invalid) result).errors())
        .extracting(FrontMatterError::kind, FrontMatterError::line)
        .containsExactly(tuple(Kind.UNTERMINATED, 1));
    assertThat(result.bodyLine()).isEqualTo(5);
  }

  @Test
  void malformedYamlOfASpecIsAnErrorWithItsLine() {
    assertThat(errors("---\ntestotter: 1\nlevel: unit\ntags: [a, b\n---\n"))
        .singleElement()
        .satisfies(error -> {
          assertThat(error.kind()).isEqualTo(Kind.MALFORMED_YAML);
          assertThat(error.line()).isEqualTo(4);
          assertThat(error.message()).startsWith("malformed YAML: ");
        });
  }

  @Test
  void yamlErrorsWithoutPositionReportLineOne() {
    assertThat(errors("---\ntestotter: 1\n? [a, b]\n: c\n---\n"))
        .extracting(FrontMatterError::kind, FrontMatterError::line)
        .containsExactly(tuple(Kind.MALFORMED_YAML, 1));
  }
}
