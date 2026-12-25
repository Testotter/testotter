package io.github.testotter.core.spec;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class GlobTest {

  @ParameterizedTest
  @CsvSource({
    "specs/**/*.md, specs/refund.md, true",
    "specs/**/*.md, specs/payment/eu/refund.md, true",
    "specs/**/*.md, specs/refund.txt, false",
    "specs/**/*.md, other/refund.md, false",
    "specs/**/*.md, specsx/refund.md, false",
    "**/*.md, refund.md, true",
    "specs/*.md, specs/payment/refund.md, false",
    "specs/?.md, specs/a.md, true",
    "specs/?.md, specs/ab.md, false",
    "specs/a.md, specs/aXmd, false",
    "specs/**, specs/a/b.md, true",
    "specs/(x)+.md, specs/(x)+.md, true"
  })
  void matchesRepoRelativePaths(final String glob, final String path, final boolean expected) {
    assertThat(Glob.compile(glob).matches(path)).isEqualTo(expected);
  }

  @ParameterizedTest
  @CsvSource({
    "specs/**/*.md, specs",
    "specs/payment/*.md, specs/payment",
    "**/*.md, ''",
    "*/x/*.md, ''",
    "refund.md, ''",
    "specs/a?/b.md, specs"
  })
  void walksOnlyTheLiteralPrefix(final String glob, final String base) {
    assertThat(Glob.compile(glob).base()).isEqualTo(base);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "/specs/*.md",
        "specs//*.md",
        "../specs/*.md",
        "./specs/*.md",
        "specs\\*.md",
        "specs/"
      })
  void rejectsGlobsThatAreNotPlainRelativePaths(final String glob) {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> Glob.compile(glob))
        .withMessageContaining("invalid spec glob");
  }
}
