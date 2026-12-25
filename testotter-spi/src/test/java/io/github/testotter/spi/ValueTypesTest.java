package io.github.testotter.spi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.lang.CompileError;
import io.github.testotter.spi.lang.CompileResult;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.policy.EffectiveConfigView;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** SPI value types copy their collections, reject missing parts and never reveal secrets. */
class ValueTypesTest {

  private static final Path FILE = Path.of("src/testotterTest/java/com/acme/RefundSpecTest.java");

  @Test
  void credentialNeverPrintsItsSecret() {
    final Credential credential = new Credential("anthropic.apiKey", "sk-secret-value");

    assertThat(credential.toString())
        .contains("anthropic.apiKey")
        .doesNotContain("sk-secret-value");
    assertThat(credential.secret()).isEqualTo("sk-secret-value");
  }

  @Test
  void extensionContextAndConfigViewCopyTheirMaps() {
    final Map<String, String> settings = new HashMap<>(Map.of("model", "m1"));
    final ExtensionContext context = new ExtensionContext("anthropic", settings);
    final EffectiveConfigView config = new EffectiveConfigView(settings);

    settings.put("model", "m2");

    assertThat(context.settings()).containsEntry("model", "m1");
    assertThat(config.get("model")).contains("m1");
    assertThat(config.get("missing")).isEmpty();
  }

  @Test
  void compileResultSucceedsWithoutErrors() {
    assertThat(new CompileResult(List.of()).success()).isTrue();
    assertThat(
            new CompileResult(List.of(new CompileError(FILE, 3, "cannot find symbol"))).success())
        .isFalse();
  }

  @Test
  void usageRejectsNegativeValues() {
    assertThat(Usage.ZERO.costUsd()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThatIllegalArgumentException().isThrownBy(() -> new Usage(-1, 0, BigDecimal.ZERO));
    assertThatIllegalArgumentException().isThrownBy(() -> new Usage(0, -1, BigDecimal.ZERO));
    assertThatIllegalArgumentException().isThrownBy(() -> new Usage(0, 0, new BigDecimal("-0.01")));
  }

  @Test
  void listsAreCopied() {
    final List<Path> sources = new ArrayList<>(List.of(Path.of("src/main/java")));
    final ProjectLayout layout =
        new ProjectLayout(
            Path.of("."), sources, List.of(), List.of(), List.of(), List.of(), List.of());

    sources.clear();

    assertThat(layout.mainSources()).containsExactly(Path.of("src/main/java"));
    assertThatThrownBy(() -> layout.mainSources().add(FILE))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void agentExceptionKeepsItsCause() {
    final IllegalStateException cause = new IllegalStateException("HTTP 503");

    assertThat(new AgentException("call failed", cause)).hasCause(cause).hasMessage("call failed");
  }
}
