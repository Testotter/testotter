package io.github.testotter.core.spec;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Golden tests: each {@code golden/spec/<name>.md} parses to {@code <name>.txt} (T1.2). */
class SpecParserGoldenTest {

  static String resource(final String name) throws IOException {
    try (InputStream in = SpecParserGoldenTest.class.getResourceAsStream("/golden/spec/" + name)) {
      assertThat(in).as(name).isNotNull();
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  static ParsedSpec parse(final String name, final String text) {
    final FrontMatterResult frontMatter = FrontMatterParser.parse(text).orElseThrow();
    return SpecParser.parse(
        new SpecFile("specs/" + name + ".md", Path.of(name + ".md"), text, frontMatter));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "refund-unit",
        "refund-integration",
        "table",
        "fenced-headings",
        "list-markers",
        "and-after-then"
      })
  void parsesToTheGoldenDump(final String name) throws IOException {
    final ParsedSpec spec = parse(name, resource(name + ".md"));

    assertThat(SpecDump.render(spec)).isEqualTo(resource(name + ".txt"));
    assertThat(spec.spec()).isPresent();
  }
}
