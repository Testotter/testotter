package io.github.testotter.generate.orchestrate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.policy.EffectiveConfigView;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GenerationSettingsTest {

  @Test
  void keysThatAreNotSetHaveTheirDefaults() {
    final GenerationSettings settings =
        GenerationSettings.of(new EffectiveConfigView(Map.of("agent.generate.adapter", " ")));

    assertThat(settings.specRoots()).containsExactly("specs");
    assertThat(settings.pendingEnabled()).isFalse();
    assertThat(settings.adapter()).isEmpty();
    assertThat(settings.agentSettings()).isEmpty();
    assertThat(settings.model()).isEmpty();
    assertThat(settings.budget().maxCostUsd()).isEqualByComparingTo(new BigDecimal("5"));
    assertThat(settings.budget().maxTokens()).isEqualTo(2_000_000L);
    assertThat(settings.budget().maxClauses()).isEqualTo(200);
    assertThat(settings.maxAttempts()).isEqualTo(3);
    assertThat(settings.testTimeout()).isEqualTo(Duration.ofSeconds(30));
    assertThat(settings.runIntegration()).isFalse();
  }

  @Test
  void setKeysAreRead() {
    final GenerationSettings settings =
        GenerationSettings.of(
            new EffectiveConfigView(
                Map.of(
                    "specs", "a,b",
                    "verify.pending.enabled", "true",
                    "agent.generate.adapter", "scripted",
                    "agent.generate.settings.model", "m1",
                    "agent.budget.maxCostUsd", "0.5",
                    "agent.maxAttempts", "2",
                    "generate.maxTimeoutSeconds", "4",
                    "generate.runIntegration", "true")));

    assertThat(settings.specRoots()).isEqualTo(List.of("a", "b"));
    assertThat(settings.pendingEnabled()).isTrue();
    assertThat(settings.adapter()).isEqualTo(Optional.of("scripted"));
    assertThat(settings.model()).isEqualTo("m1");
    assertThat(settings.budget().maxCostUsd()).isEqualByComparingTo(new BigDecimal("0.5"));
    assertThat(settings.maxAttempts()).isEqualTo(2);
    assertThat(settings.testTimeout()).isEqualTo(Duration.ofSeconds(4));
    assertThat(settings.runIntegration()).isTrue();
  }

  @Test
  void valuesThatAreNotNumbersFailWithToe901() {
    assertThatThrownBy(() ->
            GenerationSettings.of(
                new EffectiveConfigView(Map.of("agent.budget.maxCostUsd", "lots"))))
        .isInstanceOfSatisfying(
            TestotterException.class, e -> assertThat(e.code()).isEqualTo("TOE-901"))
        .hasMessageContaining("agent.budget.maxCostUsd is not a number: lots");
    assertThatThrownBy(() ->
            GenerationSettings.of(new EffectiveConfigView(Map.of("agent.maxAttempts", "2.5"))))
        .isInstanceOfSatisfying(
            TestotterException.class, e -> assertThat(e.code()).isEqualTo("TOE-901"))
        .hasMessageContaining("agent.maxAttempts is not a whole number: 2.5");
  }
}
