package io.github.testotter.generate.prompt;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.generate.context.GenerationContext;
import io.github.testotter.lang.java.JavaLanguageAdapter;
import io.github.testotter.model.Level;
import io.github.testotter.spi.agent.AgentKind;
import io.github.testotter.spi.lang.PromptTemplate;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The rendered {@code junit-unit@1} prompt for the refund fixture matches the golden files. */
class PromptRendererGoldenTest {

  @TempDir private Path dir;

  @Test
  void refundPromptMatchesTheGoldenFiles() throws IOException {
    final GenerationContext context = PromptFixture.context(dir);
    final PromptTemplate template = new JavaLanguageAdapter().promptTemplate(Level.UNIT);

    final RenderedPrompt prompt =
        new PromptRenderer(PromptFixture.chain())
            .render(
                template,
                context,
                new PromptOptions(
                    PromptFixture.TEST_CLASS, AgentKind.MODEL, Optional.empty(), 30, List.of()));

    assertThat(prompt.templateId()).isEqualTo("junit-unit@1");
    assertThat(prompt.systemPrompt()).isEqualTo(PromptFixture.golden("refunds-unit.system.md"));
    assertThat(prompt.userPrompt()).isEqualTo(PromptFixture.golden("refunds-unit.user.md"));
    assertThat(prompt.redactions()).isZero();
    assertThat(prompt.chars())
        .isEqualTo(prompt.systemPrompt().length() + prompt.userPrompt().length());
  }
}
