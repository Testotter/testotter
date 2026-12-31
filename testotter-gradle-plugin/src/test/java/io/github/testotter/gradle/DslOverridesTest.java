package io.github.testotter.gradle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;

import io.github.testotter.gradle.dsl.TestotterExtension;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.gradle.api.InvalidUserDataException;
import org.gradle.api.Project;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Every DSL property becomes the override of its {@code testotter.yaml} key (LLD §16.3). */
class DslOverridesTest {

  @TempDir Path dir;

  @BeforeEach
  void realPath() {
    dir = PluginFixtures.real(dir);
  }

  private TestotterExtension dsl() {
    final Project project = PluginFixtures.builder(dir).build();
    project.getPluginManager().apply(TestotterPlugin.ID);
    return project.getExtensions().getByType(TestotterExtension.class);
  }

  @Test
  void nothingSetIsNoOverride() {
    final TestotterExtension dsl = dsl();
    dsl.getGenerate().getRedact().set(List.of());
    dsl.extensions(extensions -> extensions.extension("my-org-policy", spec -> {}));

    assertThat(DslOverrides.of(dsl, dir)).isEmpty();
  }

  @Test
  void everyPropertyHasItsKey() {
    final TestotterExtension dsl = dsl();
    dsl.getSpecs().from("specs/b", "specs/a");
    dsl.getLanguage().set("java");
    dsl.steering(steering -> {
      steering.getPacks().add("io.github.testotter.steering:junit-core:1.0.0");
      steering.getDirs().from("testotter/steering");
    });
    dsl.agent(agent -> {
      agent.generate(role -> {
        role.getAdapter().set("anthropic");
        role.getSettings().put("model", "m1");
      });
      agent.review(role -> role.getAdapter().set("claude-code"));
      agent.budget(budget -> {
        budget.getMaxCostUsd().set(2.5);
        budget.getMaxTokens().set(1000);
        budget.getMaxClauses().set(20);
      });
      agent.getMaxAttempts().set(2);
    });
    dsl.generate(generate -> {
      generate.getContextAllowlist().add("src/main/java/**");
      generate.getRedact().add("token-[a-z]+");
      generate.getRunIntegration().set(true);
      generate.getMaxTimeoutSeconds().set(60);
      generate.getIntegrationPackage().set("org.acme.integ");
    });
    dsl.verify(verify -> {
      verify.getInputsChanged().set("fail");
      verify.orphans(orphans -> {
        orphans.getBaseline().set(dir.resolve("testotter/baseline.json").toFile());
        orphans.getFailOnNew().set(false);
        orphans.getExclude().add("**/arch/**");
      });
      verify.pending(pending -> pending.getEnabled().set(true));
    });
    dsl.coverage(coverage -> {
      coverage.getMinPassing().set(0.5);
      coverage.getMinStrong().set(0.25);
      coverage.getCobertura().set(false);
      coverage.getHtml().set(false);
    });
    dsl.extensions(extensions -> {
      extensions.getEnabled().add("my-org-policy");
      extensions.getDisabled().add("report-html");
      extensions.extension("my-org-policy", spec -> spec.getSettings().put("required", "true"));
    });

    assertThat(DslOverrides.of(dsl, dir))
        .containsExactly(
            entry("agent.budget.maxClauses", 20),
            entry("agent.budget.maxCostUsd", 2.5),
            entry("agent.budget.maxTokens", 1000),
            entry("agent.generate.adapter", "anthropic"),
            entry("agent.generate.settings", Map.of("model", "m1")),
            entry("agent.maxAttempts", 2),
            entry("agent.review.adapter", "claude-code"),
            entry("coverage.cobertura", false),
            entry("coverage.html", false),
            entry("coverage.minPassing", 0.5),
            entry("coverage.minStrong", 0.25),
            entry("extensions.disabled", List.of("report-html")),
            entry("extensions.enabled", List.of("my-org-policy")),
            entry("extensions.my-org-policy.settings", Map.of("required", "true")),
            entry("generate.contextAllowlist", List.of("src/main/java/**")),
            entry("generate.integrationPackage", "org.acme.integ"),
            entry("generate.maxTimeoutSeconds", 60),
            entry("generate.redact", List.of("token-[a-z]+")),
            entry("generate.runIntegration", true),
            entry("language", "java"),
            entry("specs", List.of("specs/a", "specs/b")),
            entry("steering.dirs", List.of("testotter/steering")),
            entry("steering.packs", List.of("io.github.testotter.steering:junit-core:1.0.0")),
            entry("verify.inputsChanged", "fail"),
            entry("verify.orphans.baseline", "testotter/baseline.json"),
            entry("verify.orphans.exclude", List.of("**/arch/**")),
            entry("verify.orphans.failOnNew", false),
            entry("verify.pending.enabled", true));
  }

  @Test
  void aProjectReachedThroughALinkKeepsItsFilesInside() throws IOException {
    final Path real = Files.createDirectories(dir.resolve("real"));
    final Path link = Files.createSymbolicLink(dir.resolve("link"), real);
    final Project project = PluginFixtures.project(link);
    final TestotterExtension dsl = project.getExtensions().getByType(TestotterExtension.class);
    dsl.getSpecs().from("specs");

    assertThat(DslOverrides.of(dsl, link)).containsExactly(entry("specs", List.of("specs")));
  }

  @Test
  void theProjectDirectoryItselfIsNotAFile() {
    final TestotterExtension dsl = dsl();
    dsl.getVerify().getOrphans().getBaseline().set(dir.toFile());

    assertThatThrownBy(() -> DslOverrides.of(dsl, dir))
        .isInstanceOf(InvalidUserDataException.class);
  }
}
