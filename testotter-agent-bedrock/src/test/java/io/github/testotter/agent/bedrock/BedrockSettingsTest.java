package io.github.testotter.agent.bedrock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.TestotterException;
import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BedrockSettingsTest {

  @Test
  void defaultsAndOptionalSettings() {
    final BedrockSettings plain = BedrockSettings.parse(Keys.settings("m"));
    final BedrockSettings full =
        BedrockSettings.parse(
            Keys.settings(
                "m", "endpoint", "https://vpce.example", "temperature", "1", "credential", "c"));

    assertThat(plain.credential()).isEqualTo("aws.default");
    assertThat(plain.endpoint()).isEmpty();
    assertThat(plain.temperature()).isEmpty();
    assertThat(plain.cost(1_000_000, 1_000_000)).isEqualByComparingTo("24");
    assertThat(full.endpoint()).contains(URI.create("https://vpce.example"));
    assertThat(full.temperature()).contains(1.0f);
    assertThat(full.credential()).isEqualTo("c");
    assertThat(full.inputUsdPerMTok()).isEqualTo(new BigDecimal("4"));
  }

  @Test
  void invalidSettingsFailWithToe801() {
    final List<Map.Entry<Map<String, String>, String>> cases =
        List.of(
            Map.entry(
                Map.of("region", "r"),
                "needs the setting model, e.g. global.anthropic.claude-opus-5-6"),
            Map.entry(Map.of("model", "m"), "needs the setting region, e.g. eu-west-1"),
            Map.entry(
                Map.of("model", "m", "region", "r", "inputUsdPerMTok", "1"),
                "settings inputUsdPerMTok and outputUsdPerMTok must be set together"),
            Map.entry(
                Map.of("model", "m", "region", "r", "outputUsdPerMTok", "1"),
                "settings inputUsdPerMTok and outputUsdPerMTok must be set together"),
            Map.entry(
                Map.of(
                    "model", "m", "region", "r", "inputUsdPerMTok", "-1", "outputUsdPerMTok", "1"),
                "settings inputUsdPerMTok and outputUsdPerMTok must not be negative"),
            Map.entry(
                Map.of(
                    "model", "m", "region", "r", "inputUsdPerMTok", "1", "outputUsdPerMTok", "-1"),
                "settings inputUsdPerMTok and outputUsdPerMTok must not be negative"),
            Map.entry(
                Map.of(
                    "model", "m", "region", "r", "inputUsdPerMTok", "x", "outputUsdPerMTok", "1"),
                "setting inputUsdPerMTok must be a number, not x"),
            Map.entry(
                Keys.settings("m", "temperature", "hot"),
                "setting temperature must be a number, not hot"),
            Map.entry(
                Keys.settings("m", "endpoint", "ftp://h"),
                "setting endpoint must be an http or https URL, not ftp://h"),
            Map.entry(
                Keys.settings("m", "endpoint", "http:///x"),
                "setting endpoint must be an http or https URL, not http:///x"),
            Map.entry(
                Keys.settings("m", "endpoint", "http://bad host"),
                "setting endpoint must be an http or https URL, not http://bad host"));
    for (final Map.Entry<Map<String, String>, String> invalid : cases) {
      assertThatThrownBy(() -> BedrockSettings.parse(invalid.getKey()))
          .as(invalid.getValue())
          .isInstanceOfSatisfying(
              TestotterException.class, e -> assertThat(e.code()).isEqualTo("TOE-801"))
          .hasMessage("the bedrock adapter " + invalid.getValue());
    }
  }

  @Test
  void withoutPricesTheModelFailsWithToe802() {
    assertThatThrownBy(() -> BedrockSettings.parse(Map.of("model", "m", "region", "r")))
        .isInstanceOfSatisfying(
            TestotterException.class, e -> assertThat(e.code()).isEqualTo("TOE-802"))
        .hasMessage("the bedrock adapter has no price for model m");
  }

  @Test
  void theToe802HintSaysWhereToFindThePrices() {
    assertThatThrownBy(() -> BedrockSettings.parse(Map.of("model", "m", "region", "r")))
        .isInstanceOfSatisfying(
            TestotterException.class,
            e ->
                assertThat(e.hint())
                    .isEqualTo(
                        "set agent.generate.settings.inputUsdPerMTok and outputUsdPerMTok in"
                            + " testotter.yaml to the on-demand USD prices per million input and"
                            + " output tokens of m in r (https://aws.amazon.com/bedrock/pricing/,"
                            + " or your negotiated AWS prices)"));
  }
}
