package io.github.testotter.engine.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.TestotterException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigLoaderTest {

  @TempDir Path project;
  @TempDir Path elsewhere;

  @Test
  void explicitFileIsResolvedAgainstTheProject() throws Exception {
    Files.createDirectories(project.resolve("conf"));
    Files.writeString(
        project.resolve("conf/custom.yaml"),
        "testotter: 1\nlanguage: kotlin\n",
        StandardCharsets.UTF_8);

    final TestotterConfig config =
        ConfigLoader.load(
            project, Optional.of(Path.of("conf/custom.yaml")), ConfigOverrides.none("cli"));

    assertThat(config.language()).isEqualTo("kotlin");
    assertThat(config.effective().get("language").orElseThrow().source().location())
        .isEqualTo("conf/custom.yaml:2");
  }

  @Test
  void fileOutsideTheProjectKeepsItsPath() throws Exception {
    final Path file = elsewhere.resolve("shared.yaml");
    Files.writeString(file, "testotter: 1\nlanguag: java\n", StandardCharsets.UTF_8);

    assertThatThrownBy(
            () -> ConfigLoader.load(project, Optional.of(file), ConfigOverrides.none("cli")))
        .hasMessageContaining(file.toString().replace('\\', '/') + ":2: unknown key languag");
  }

  @Test
  void missingExplicitFileIsAnError() {
    assertThatThrownBy(() ->
            ConfigLoader.load(
                project, Optional.of(Path.of("missing.yaml")), ConfigOverrides.none("cli")))
        .isInstanceOf(TestotterException.class)
        .hasFieldOrPropertyWithValue("code", "TOE-603")
        .hasMessageStartingWith("cannot read configuration missing.yaml: ");
  }

  @Test
  void defaultFileIsRead() throws Exception {
    Files.writeString(
        project.resolve("testotter.yaml"), "testotter: 1\nspecs: [docs]\n", StandardCharsets.UTF_8);

    assertThat(ConfigLoader.load(project, Optional.empty(), ConfigOverrides.none("cli")).specs())
        .containsExactly("docs");
  }

  @Test
  void viewFlattensForPolicies() {
    final TestotterConfig config =
        ConfigLoader.parse(
            "testotter: 1\nspecs: [a, b]\nagent: { generate: { adapter: x, settings: { model: m } } }\n",
            "testotter.yaml",
            ConfigOverrides.none("cli"));

    assertThat(config.effective().view().values())
        .containsEntry("specs", "a,b")
        .containsEntry("agent.generate.adapter", "x")
        .containsEntry("agent.generate.settings.model", "m")
        .containsEntry("agent.budget.maxCostUsd", "5")
        .containsEntry("coverage.html", "true")
        .doesNotContainKey("agent.generate.settings");
  }

  @Test
  void viewEscapesListElementsSoTheyReadBackUnchanged() {
    final TestotterConfig config =
        ConfigLoader.parse(
            "testotter: 1\ngenerate: { redact: ['id\\d{3,5}', 'a,b'] }\n",
            "testotter.yaml",
            ConfigOverrides.none("cli"));

    assertThat(config.effective().view().get("generate.redact")).contains("id\\\\d{3\\,5},a\\,b");
    assertThat(config.effective().view().list("generate.redact"))
        .containsExactly("id\\d{3,5}", "a,b");
    assertThat(config.effective().view().list("generate.contextAllowlist"))
        .containsExactly("src/main/java/**", "src/testotterSupport/java/**");
  }

  @Test
  void requiredExtensionsAreThoseWithRequiredTrue() {
    final TestotterConfig config =
        ConfigFixtures.parse(
            """
            testotter: 1
            extensions:
              org-audit: { settings: { required: true } }
              report-json: { settings: { required: false } }
              org-policy: { settings: { endpoint: x } }
              audit-file: { settings: { required: true } }
            """);

    assertThat(config.extensions().required()).containsExactly("audit-file", "org-audit");
  }

  @Test
  void typedConfigNeedsEveryDefaultedKey() {
    assertThatThrownBy(() -> TestotterConfig.from(new EffectiveConfig(new TreeMap<>())))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("missing configuration key specs");
  }

  @Test
  void failInputsChangedIsTyped() {
    assertThat(
            ConfigFixtures.parse("testotter: 1\nverify: { inputsChanged: fail }\n")
                .verify()
                .inputsChanged())
        .isEqualTo(TestotterConfig.InputsChanged.FAIL);
  }
}
