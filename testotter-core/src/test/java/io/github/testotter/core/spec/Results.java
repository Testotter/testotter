package io.github.testotter.core.spec;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

/** Parses front matter in tests and unwraps the expected result type. */
final class Results {

  private Results() {}

  static FrontMatter parsed(final String text) {
    final FrontMatterResult result = FrontMatterParser.parse(text).orElseThrow();
    assertThat(result).isInstanceOf(FrontMatterResult.Parsed.class);
    return ((FrontMatterResult.Parsed) result).frontMatter();
  }

  static List<FrontMatterError> errors(final String text) {
    final FrontMatterResult result = FrontMatterParser.parse(text).orElseThrow();
    assertThat(result).isInstanceOf(FrontMatterResult.Invalid.class);
    return ((FrontMatterResult.Invalid) result).errors();
  }
}
