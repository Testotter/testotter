package io.github.testotter.engine.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.TestotterException;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** Front-end overrides (LLD §26.3). */
class ConfigOverrideTest {

  @Test
  void overrideWinsOverDefault() {
    final EffectiveConfig config =
        ConfigLoader.parse(
                "testotter: 1\n",
                "testotter.yaml",
                new ConfigOverrides("cli", Map.of("coverage.html", false)))
            .effective();

    assertThat(config.get("coverage.html").orElseThrow())
        .isEqualTo(new ConfigValue(false, new ConfigSource(ConfigSource.Kind.OVERRIDE, "cli")));
  }

  @Test
  void extensionSettingsFollowTheSameOrder() {
    final String key = "extensions.my-ext.settings";
    final TestotterConfig config =
        ConfigLoader.parse(
            "testotter: 1\nextensions: { my-ext: { settings: { required: 'true' } } }\n",
            "testotter.yaml",
            new ConfigOverrides("cli", Map.of(key, Map.of("required", false))));

    assertThat(config.effective().get(key).orElseThrow().source().kind())
        .isEqualTo(ConfigSource.Kind.OVERRIDE);
    assertThat(config.extensions().settings()).containsEntry("my-ext", Map.of("required", "false"));
  }

  @Test
  void invalidOverridesAreReportedTogether() {
    final Map<String, Object> values = new TreeMap<>();
    values.put("testotter", 2);
    values.put("languag", "java");
    values.put("coverage.html", "yes");
    values.put("agent.maxAttempts", "many");
    values.put("specs", "specs");
    values.put("agent.generate.settings", "model=x");
    values.put("coverage.minStrong", "NaN");

    assertThatThrownBy(() ->
            ConfigLoader.parse(
                "testotter: 1\n", "testotter.yaml", new ConfigOverrides("cli", values)))
        .isInstanceOf(TestotterException.class)
        .hasFieldOrPropertyWithValue("code", "TOE-602")
        .hasMessage(
            """
            invalid cli configuration override:
            agent.generate.settings: expected a map of values
            agent.maxAttempts: expected a whole number of at least 1
            coverage.html: expected true or false
            coverage.minStrong: expected a number from 0 to 1, found NaN
            languag: unknown key languag
            specs: expected a list of values
            testotter: unknown key testotter\
            """
                .replace("languag: unknown key languag", "unknown key languag")
                .replace("testotter: unknown key testotter", "unknown key testotter"));
  }

  @Test
  void overrideListValuesBecomeText() {
    assertThat(
            ConfigLoader.parse(
                    "testotter: 1\n",
                    "testotter.yaml",
                    new ConfigOverrides("cli", Map.of("specs", List.of("x", 2))))
                .specs())
        .containsExactly("x", "2");
  }
}
