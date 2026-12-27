package io.github.testotter.gradle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.engine.config.ConfigLoader;
import io.github.testotter.engine.config.ConfigOverrides;
import io.github.testotter.engine.config.ConfigSource;
import io.github.testotter.engine.config.EffectiveConfig;
import io.github.testotter.gradle.dsl.TestotterExtension;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.gradle.api.InvalidUserDataException;
import org.gradle.api.Project;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The DSL merged with {@code testotter.yaml} (plan T7.2, LLD §26.2): only the file, only the DSL,
 * and both, where the DSL wins per property.
 */
class ConfigMergeTest {

  private static final String YAML =
      """
      testotter: 1
      language: java
      coverage: { minPassing: 0.5, html: false }
      generate: { redact: ["secret-[0-9]+"] }
      """;

  @TempDir Path dir;

  @BeforeEach
  void realPath() {
    dir = PluginFixtures.real(dir);
  }

  private Project project() {
    final Project project = PluginFixtures.builder(dir).build();
    project.getPluginManager().apply(TestotterPlugin.ID);
    return project;
  }

  private static TestotterExtension dsl(final Project project) {
    return project.getExtensions().getByType(TestotterExtension.class);
  }

  private EffectiveConfig effective(final Project project) {
    return ConfigLoader.load(
            dir,
            Optional.empty(),
            new ConfigOverrides(DslOverrides.FRONT_END, DslOverrides.of(dsl(project), dir)))
        .effective();
  }

  /** A value as {@code testotterConfig} prints it: {@code <value> # <source>}. */
  private static String shown(final EffectiveConfig config, final String key) {
    final var value = config.get(key).orElseThrow();
    return value.text() + "  # " + value.source();
  }

  private static void configure(final TestotterExtension dsl) {
    dsl.getSpecs().from("docs/specs");
    dsl.coverage(coverage -> coverage.getMinPassing().set(0.8));
    dsl.getGenerate().getContextAllowlist().add("src/main/java/com/acme/**");
    dsl.agent(agent -> agent.generate(role -> role.getAdapter().set("scripted")));
  }

  @Test
  void onlyTheFile() throws IOException {
    Files.writeString(dir.resolve("testotter.yaml"), YAML, StandardCharsets.UTF_8);

    final EffectiveConfig config = effective(project());

    assertThat(shown(config, "coverage.minPassing")).isEqualTo("0.5  # testotter.yaml:3");
    assertThat(shown(config, "generate.redact")).startsWith("[secret-[0-9]+]  # ");
    assertThat(shown(config, "specs")).endsWith("  # " + ConfigSource.DEFAULT.toString());
  }

  @Test
  void onlyTheDsl() {
    final Project project = project();
    configure(dsl(project));

    final EffectiveConfig config = effective(project);

    assertThat(shown(config, "coverage.minPassing")).isEqualTo("0.8  # gradle");
    assertThat(shown(config, "specs")).startsWith("[docs/specs]  # ");
    assertThat(shown(config, "generate.contextAllowlist"))
        .startsWith("[src/main/java/com/acme/**]  # ");
    assertThat(shown(config, "agent.generate.adapter")).startsWith("scripted  # ");
    assertThat(shown(config, "coverage.html")).endsWith("  # default");
  }

  @Test
  void bothWithTheDslWinningPerProperty() throws IOException {
    Files.writeString(dir.resolve("testotter.yaml"), YAML, StandardCharsets.UTF_8);
    final Project project = project();
    configure(dsl(project));

    final EffectiveConfig config = effective(project);

    assertThat(shown(config, "coverage.minPassing")).isEqualTo("0.8  # gradle");
    // Keys the DSL leaves alone keep the file's value; an empty DSL list is no override.
    assertThat(shown(config, "coverage.html")).isEqualTo("false  # testotter.yaml:3");
    assertThat(shown(config, "generate.redact")).startsWith("[secret-[0-9]+]  # ");
    assertThat(shown(config, "language")).endsWith("  # testotter.yaml:2");
  }

  @Test
  void filesOutsideTheProjectAreRejected() {
    final Project project = project();
    dsl(project).getSteering().getDirs().from(dir.resolveSibling("elsewhere"));

    assertThatThrownBy(() -> DslOverrides.of(dsl(project), dir))
        .isInstanceOf(InvalidUserDataException.class)
        .hasMessageContaining("is not inside the project directory");
  }
}
