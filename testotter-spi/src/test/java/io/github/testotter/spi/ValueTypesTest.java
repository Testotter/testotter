package io.github.testotter.spi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Level;
import io.github.testotter.model.SourceRange;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.lang.CompileError;
import io.github.testotter.spi.lang.CompileResult;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.SubjectModel;
import io.github.testotter.spi.lang.SupportIndex;
import io.github.testotter.spi.policy.EffectiveConfigView;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
  void configViewReadsEscapedLists() {
    final EffectiveConfigView config =
        new EffectiveConfigView(
            Map.of("a", "x,y\\,z,w\\\\v", "empty", "", "one", "src/main/java/**"));

    assertThat(config.list("a")).containsExactly("x", "y,z", "w\\v");
    assertThat(config.list("one")).containsExactly("src/main/java/**");
    assertThat(config.list("empty")).isEmpty();
    assertThat(config.list("missing")).isEmpty();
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
  void projectLayoutDefaultsTheOutputDirectory() {
    final Path project = Path.of("project");
    final ProjectLayout layout =
        new ProjectLayout(
            project, List.of(), List.of(), List.of(), List.of(), List.of(), List.of());

    assertThat(layout.outputDir()).isEqualTo(project.resolve("build/testotter/generate/classes"));
    assertThat(
            new ProjectLayout(
                    project,
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    Path.of("out"))
                .outputDir())
        .isEqualTo(Path.of("out"));
    assertThatNullPointerException()
        .isThrownBy(() ->
            new ProjectLayout(
                null, List.of(), List.of(), List.of(), List.of(), List.of(), List.of()))
        .withMessage("projectDir");
    assertThatNullPointerException()
        .isThrownBy(() ->
            new ProjectLayout(
                project, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), null))
        .withMessage("outputDir");
  }

  @Test
  void newContextAndGuardrailComponentsAreCopiedAndRequired() {
    final List<Path> files = new ArrayList<>(List.of(FILE));
    final List<String> referenced = new ArrayList<>(List.of("com.acme.Money"));
    final SubjectModel subject = new SubjectModel("class A;", "sha256:1", files, referenced);
    final SupportIndex support = new SupportIndex("", "sha256:2", files, referenced);
    final Set<String> types = new HashSet<>(Set.of("com.acme.A"));
    final ClauseView clause =
        new ClauseView(
            "specs/a.md",
            Level.UNIT,
            new Clause(
                new ClauseId("REFUND-001"),
                "A",
                List.of(),
                Optional.empty(),
                List.of(),
                Optional.empty(),
                Optional.empty(),
                new SourceRange(1, 1),
                Map.of()),
            List.of(),
            types);

    files.clear();
    types.clear();
    referenced.clear();

    assertThat(subject.files()).containsExactly(FILE);
    assertThat(support.files()).containsExactly(FILE);
    assertThat(subject.types()).containsExactly("com.acme.Money");
    assertThat(support.types()).containsExactly("com.acme.Money");

    assertThat(clause.allowedTypes()).containsExactly("com.acme.A");
    final Path root = Path.of("src/testotterTest/java");
    assertThatNullPointerException()
        .isThrownBy(() -> new GeneratedFileView(FILE, "", null, root))
        .withMessage("plannedPath");
    assertThatNullPointerException()
        .isThrownBy(() -> new GeneratedFileView(FILE, "", FILE, null))
        .withMessage("managedRoot");
  }

  @Test
  void agentExceptionKeepsItsCause() {
    final IllegalStateException cause = new IllegalStateException("HTTP 503");

    assertThat(new AgentException("call failed", cause)).hasCause(cause).hasMessage("call failed");
  }
}
