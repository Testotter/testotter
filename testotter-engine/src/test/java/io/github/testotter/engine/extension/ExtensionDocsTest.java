package io.github.testotter.engine.extension;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.TestotterExtension;
import java.io.IOException;
import java.lang.reflect.ParameterizedType;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * {@code docs/extensions.md} documents every SPI of the registry with its TCK contract (plan T10.7,
 * LLD §23, §29).
 */
class ExtensionDocsTest {

  private static final Pattern HEADING = Pattern.compile("#{1,3} ");
  private static final Pattern SECTION = Pattern.compile("### `(\\w+)`");
  private static final Pattern CONTRACT = Pattern.compile("`(\\w+Contract)`");

  @Test
  void everySpiHasASection() throws IOException {
    assertThat(sections().keySet())
        .containsExactlyInAnyOrderElementsOf(
            ExtensionRegistry.SPIS.stream().map(Class::getSimpleName).toList());
  }

  @Test
  void everySectionNamesTheContractOfItsSpi() throws Exception {
    final Map<String, String> sections = sections();
    for (final Class<? extends TestotterExtension> spi : ExtensionRegistry.SPIS) {
      final Matcher contract = CONTRACT.matcher(sections.getOrDefault(spi.getSimpleName(), ""));
      assertThat(contract.find())
          .as("a contract in the section of %s", spi.getSimpleName())
          .isTrue();
      final Class<?> type = Class.forName("io.github.testotter.tck." + contract.group(1));
      final ParameterizedType parent = (ParameterizedType) type.getGenericSuperclass();

      assertThat(List.of(parent.getActualTypeArguments()))
          .as("%s tests %s", type.getSimpleName(), spi.getSimpleName())
          .containsExactly(spi);
    }
  }

  private static Map<String, String> sections() throws IOException {
    final String text =
        Files.readString(
            Path.of(System.getProperty("testotter.docsDir", "../docs"), "extensions.md"),
            StandardCharsets.UTF_8);
    final Map<String, String> sections = new LinkedHashMap<>();
    String name = "";
    final StringBuilder body = new StringBuilder();
    boolean fenced = false;
    for (final String line : text.split("\r?\n", -1)) {
      if (line.startsWith("```")) {
        fenced = !fenced;
      }
      if (!fenced && HEADING.matcher(line).lookingAt()) {
        if (!name.isEmpty()) {
          sections.put(name, body.toString());
        }
        final Matcher section = SECTION.matcher(line);
        name = section.matches() ? section.group(1) : "";
        body.setLength(0);
      } else {
        body.append(line).append('\n');
      }
    }
    if (!name.isEmpty()) {
      sections.put(name, body.toString());
    }
    return sections;
  }
}
