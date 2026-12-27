package io.github.testotter.agent.anthropic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.TestotterException;
import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AnthropicSettingsTest {

  @Test
  void defaultsApplyToAModelFromThePriceTable() {
    final AnthropicSettings settings = AnthropicSettings.parse(Map.of("model", "claude-opus-5-6"));

    assertThat(settings.credential()).isEqualTo("anthropic.apiKey");
    assertThat(settings.baseUrl()).isEqualTo(URI.create("https://api.anthropic.com"));
    assertThat(settings.maxTokens()).isEmpty();
    assertThat(settings.effort()).isEmpty();
    assertThat(settings.temperature()).isEmpty();
    assertThat(settings.price())
        .isEqualTo(new Price(new BigDecimal("4.00"), new BigDecimal("20.00")));
  }

  @Test
  void aTrailingSlashOfTheBaseUrlIsDropped() {
    assertThat(
            AnthropicSettings.parse(Map.of("model", "claude-opus-5-6", "baseUrl", "http://h:1/p/"))
                .baseUrl())
        .isEqualTo(URI.create("http://h:1/p"));
  }

  @Test
  void anHttpsBaseUrlAndPriceOverridesAreAccepted() {
    final AnthropicSettings settings =
        AnthropicSettings.parse(
            Map.of(
                "model", "proxy",
                "baseUrl", "https://proxy.example",
                "inputUsdPerMTok", "0",
                "outputUsdPerMTok", "0.5"));

    assertThat(settings.baseUrl()).isEqualTo(URI.create("https://proxy.example"));
    assertThat(settings.price()).isEqualTo(new Price(BigDecimal.ZERO, new BigDecimal("0.5")));
  }

  @Test
  void invalidSettingsFailWithToe801() {
    final List<Map.Entry<Map<String, String>, String>> cases =
        List.of(
            Map.entry(Map.of(), "needs the setting model, e.g. claude-opus-5-6"),
            Map.entry(
                Map.of("model", "claude-opus-5-6", "effort", "huge"),
                "setting effort must be one of low, medium, high, xhigh, max, not huge"),
            Map.entry(
                Map.of("model", "claude-opus-5-6", "maxTokens", "0"),
                "setting maxTokens must be a positive whole number, not 0"),
            Map.entry(
                Map.of("model", "claude-opus-5-6", "maxTokens", "many"),
                "setting maxTokens must be a positive whole number, not many"),
            Map.entry(
                Map.of("model", "claude-opus-5-6", "temperature", "warm"),
                "setting temperature must be a number, not warm"),
            Map.entry(
                Map.of("model", "claude-opus-5-6", "baseUrl", "ftp://host"),
                "setting baseUrl must be an http or https URL, not ftp://host"),
            Map.entry(
                Map.of("model", "claude-opus-5-6", "baseUrl", "http:///nohost"),
                "setting baseUrl must be an http or https URL, not http:///nohost"),
            Map.entry(
                Map.of("model", "claude-opus-5-6", "baseUrl", "http://bad host"),
                "setting baseUrl must be an http or https URL, not http://bad host"),
            Map.entry(
                Map.of("model", "m", "inputUsdPerMTok", "1"),
                "settings inputUsdPerMTok and outputUsdPerMTok must be set together"),
            Map.entry(
                Map.of("model", "m", "outputUsdPerMTok", "1"),
                "settings inputUsdPerMTok and outputUsdPerMTok must be set together"),
            Map.entry(
                Map.of("model", "m", "inputUsdPerMTok", "-1", "outputUsdPerMTok", "1"),
                "settings inputUsdPerMTok and outputUsdPerMTok must not be negative"),
            Map.entry(
                Map.of("model", "m", "inputUsdPerMTok", "1", "outputUsdPerMTok", "-1"),
                "settings inputUsdPerMTok and outputUsdPerMTok must not be negative"));
    for (final Map.Entry<Map<String, String>, String> invalid : cases) {
      assertThatThrownBy(() -> AnthropicSettings.parse(invalid.getKey()))
          .as(invalid.getValue())
          .isInstanceOfSatisfying(
              TestotterException.class, e -> assertThat(e.code()).isEqualTo("TOE-801"))
          .hasMessage("the anthropic adapter " + invalid.getValue());
    }
  }

  @Test
  void aModelWithoutAPriceFailsWithToe802() {
    assertThatThrownBy(() -> AnthropicSettings.parse(Map.of("model", "claude-unknown-1")))
        .isInstanceOfSatisfying(
            TestotterException.class, e -> assertThat(e.code()).isEqualTo("TOE-802"))
        .hasMessage("the anthropic adapter has no price for model claude-unknown-1");
  }

  @Test
  void negativeTablePricesAreRejected() {
    assertThatThrownBy(() -> new Price(BigDecimal.ONE, BigDecimal.valueOf(-1)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new Price(BigDecimal.valueOf(-1), BigDecimal.ONE))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
