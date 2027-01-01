package io.github.testotter.core.lint;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * {@code docs/rules.md} documents every built-in lint rule with its severity (plan T10.7, LLD §6).
 */
class LintRulesDocsTest {

  private static final Pattern RULE = Pattern.compile("^### (TOL\\d{3}) .+$", Pattern.MULTILINE);
  private static final Pattern SEVERITY = Pattern.compile("\\*\\*Severity:\\*\\* (error|warn)\\b");

  @Test
  void everyRuleIsDocumentedOnce() throws IOException {
    final Matcher heading = RULE.matcher(text());
    final List<String> ids = new ArrayList<>();
    while (heading.find()) {
      ids.add(heading.group(1));
    }

    assertThat(ids).containsExactlyElementsOf(Rules.builtIn().stream().map(LintRule::id).toList());
  }

  @Test
  void documentedSeverityIsTheRules() throws IOException {
    final Map<String, String> documented = documented();
    for (final LintRule rule : Rules.builtIn()) {
      final Matcher severity = SEVERITY.matcher(documented.getOrDefault(rule.id(), ""));

      assertThat(severity.find()).as("severity of %s", rule.id()).isTrue();
      assertThat(severity.group(1))
          .as("severity of %s", rule.id())
          .isEqualTo(rule.severity().name().toLowerCase(Locale.ROOT));
    }
  }

  /** The text of each lint rule section, by rule ID, in document order. */
  private static Map<String, String> documented() throws IOException {
    final String text = text();
    final Map<String, String> sections = new LinkedHashMap<>();
    final Matcher heading = RULE.matcher(text);
    while (heading.find()) {
      final int next = text.indexOf("\n#", heading.end());
      sections.put(
          heading.group(1), text.substring(heading.end(), next < 0 ? text.length() : next));
    }
    return sections;
  }

  private static String text() throws IOException {
    return Files.readString(
            Path.of(System.getProperty("testotter.docsDir", "../docs"), "rules.md"),
            StandardCharsets.UTF_8)
        .replace("\r\n", "\n");
  }
}
