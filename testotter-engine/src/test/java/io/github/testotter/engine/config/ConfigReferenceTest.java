package io.github.testotter.engine.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The key table of {@code docs/configuration.md} is generated from {@link ConfigSchema} (plan
 * T10.7). Run {@code ./gradlew :testotter-engine:test -Ptestotter.updateDocs=true} to regenerate it
 * after a schema change, then describe the new keys.
 */
class ConfigReferenceTest {

  @Test
  void keyTableIsGeneratedFromTheSchema() throws IOException {
    final String expected = ConfigReference.expected();

    assertThat(ConfigReference.read())
        .as("docs/configuration.md; -Ptestotter.updateDocs=true regenerates the key table")
        .isEqualTo(expected);
  }

  @Test
  void everyKeyIsDescribed() throws IOException {
    final Map<String, String> descriptions = ConfigReference.descriptions(ConfigReference.read());

    assertThat(descriptions.keySet()).containsExactlyElementsOf(ConfigReference.keyNames());
    assertThat(descriptions.entrySet())
        .filteredOn(entry -> entry.getValue().isBlank())
        .extracting(Map.Entry::getKey)
        .as("keys without a description")
        .isEmpty();
  }

  @Test
  void typesNameTheirRange() {
    final Map<String, ConfigKey> keys = ConfigSchema.fixedKeys();

    assertThat(ConfigReference.type(keys.get("agent.maxAttempts"))).isEqualTo("integer ≥ 1");
    assertThat(ConfigReference.type(keys.get("agent.budget.maxCostUsd"))).isEqualTo("number ≥ 0");
    assertThat(ConfigReference.type(keys.get("verify.inputsChanged")))
        .isEqualTo("`warn` or `fail`");
    assertThat(ConfigReference.defaultText(keys.get("generate.integrationPackage")))
        .isEqualTo("none");
    assertThat(ConfigReference.defaultText(keys.get("specs"))).isEqualTo("`[specs]`");
  }
}
