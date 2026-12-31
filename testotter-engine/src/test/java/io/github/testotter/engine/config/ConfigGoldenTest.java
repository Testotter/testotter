package io.github.testotter.engine.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigGoldenTest {

  @TempDir Path project;

  @Test
  void fullExampleResolvesToTheGolden() {
    final TestotterConfig config =
        ConfigFixtures.parse(ConfigFixtures.resource(ConfigFixtures.FULL));

    assertThat(config.effective().render())
        .isEqualTo(ConfigFixtures.resource("golden/config/full.txt"));
  }

  @Test
  void projectWithoutFileUsesTheDefaults() {
    final TestotterConfig config =
        ConfigLoader.load(project, Optional.empty(), ConfigOverrides.none("gradle"));

    assertThat(config.effective().render())
        .isEqualTo(ConfigFixtures.resource("golden/config/defaults.txt"));
  }

  @Test
  void fullExampleIsTyped() {
    final TestotterConfig config =
        ConfigFixtures.parse(ConfigFixtures.resource(ConfigFixtures.FULL));

    assertThat(config.specs()).containsExactly("specs");
    assertThat(config.language()).isEqualTo("java");
    assertThat(config.layout())
        .isEqualTo(
            new TestotterConfig.Layout(
                List.of("src/main/java"),
                List.of("src/testotterSupport/java"),
                "src/testotterTest/java",
                "src/testotterIntegrationTest/java",
                List.of("src/test/java")));
    assertThat(config.steering())
        .isEqualTo(new TestotterConfig.Steering(List.of(), List.of("testotter/steering")));
    assertThat(config.agent())
        .isEqualTo(
            new TestotterConfig.Agent(
                new TestotterConfig.AgentRole(
                    Optional.of("anthropic"), Map.of("model", "example-model")),
                new TestotterConfig.AgentRole(Optional.of("claude-code"), Map.of()),
                new TestotterConfig.Budget(BigDecimal.valueOf(5), 2_000_000, 200),
                3));
    assertThat(config.generate())
        .isEqualTo(
            new TestotterConfig.Generate(
                List.of("src/main/java/**"), List.of(), false, 30, Optional.of("org.acme.integ")));
    assertThat(config.verify())
        .isEqualTo(
            new TestotterConfig.Verify(
                TestotterConfig.InputsChanged.WARN,
                new TestotterConfig.Orphans("testotter/baseline.json", true, List.of()),
                false));
    assertThat(config.coverage()).isEqualTo(new TestotterConfig.Coverage(0.0, 0.0, true, true));
    assertThat(config.extensions())
        .isEqualTo(
            new TestotterConfig.Extensions(
                List.of(), List.of(), Map.of("my-org-policy", Map.of())));
  }

  @Test
  void defaultsHaveNoAdapters() {
    final TestotterConfig config =
        ConfigLoader.load(project, Optional.empty(), ConfigOverrides.none("gradle"));

    assertThat(config.agent().generate().adapter()).isEmpty();
    assertThat(config.agent().review().adapter()).isEmpty();
    assertThat(config.effective().get("agent.generate.adapter")).isEmpty();
  }

  @Test
  void crlfFileReadsLikeLf() throws Exception {
    final String yaml = ConfigFixtures.resource(ConfigFixtures.FULL);
    Files.writeString(
        project.resolve("testotter.yaml"), yaml.replace("\n", "\r\n"), StandardCharsets.UTF_8);

    final TestotterConfig config =
        ConfigLoader.load(project, Optional.empty(), ConfigOverrides.none("cli"));

    assertThat(config.effective().render())
        .isEqualTo(ConfigFixtures.resource("golden/config/full.txt"));
  }
}
