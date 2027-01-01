package io.github.testotter.lang.java.guardrail;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.guardrail.GuardrailRule;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** {@code docs/rules.md} documents every built-in guardrail rule (plan T10.7, LLD §10.4). */
class GuardrailDocsTest {

  private static final Pattern RULE = Pattern.compile("^### (G\\d{3}) .+$", Pattern.MULTILINE);

  @Test
  void everyBuiltInRuleIsDocumentedOnceInOrder() throws IOException {
    final String text =
        Files.readString(
                Path.of(System.getProperty("testotter.docsDir", "../docs"), "rules.md"),
                StandardCharsets.UTF_8)
            .replace("\r\n", "\n");
    final Matcher heading = RULE.matcher(text);
    final List<String> ids = new ArrayList<>();
    while (heading.find()) {
      ids.add(heading.group(1));
    }

    assertThat(ids)
        .containsExactlyElementsOf(
            JavaGuardrails.rules().stream().map(GuardrailRule::ruleId).toList());
  }
}
