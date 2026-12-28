package io.github.testotter.agent.claudecode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.TestotterException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ClaudeCodeSettingsTest {

  @Test
  void defaultsApplyWhenOnlyTheModelIsSet() {
    assertThat(ClaudeCodeSettings.parse(Map.of("model", " claude-opus-5-6 ")))
        .isEqualTo(
            new ClaudeCodeSettings(
                "claude",
                "claude-opus-5-6",
                List.of("Read", "Write", "Edit", "Glob", "Grep"),
                true,
                20,
                Optional.empty(),
                List.of(),
                Optional.empty(),
                List.of()));
  }

  @Test
  void everySettingIsRead() {
    final ClaudeCodeSettings settings =
        ClaudeCodeSettings.parse(
            Map.of(
                "model", "claude-sonnet-5",
                "command", "/opt/claude/bin/claude",
                "allowedTools", "Read,,Write ,Bash",
                "bare", "false",
                "maxTurns", "7",
                "maxBudgetUsd", "1.5",
                "passEnv", "AWS_*,CLAUDE_CODE_USE_BEDROCK",
                "credential", "anthropic.apiKey",
                "extraArgs", "--verbose --effort=high"));

    assertThat(settings)
        .isEqualTo(
            new ClaudeCodeSettings(
                "/opt/claude/bin/claude",
                "claude-sonnet-5",
                List.of("Read", "Write", "Bash"),
                false,
                7,
                Optional.of(new BigDecimal("1.5")),
                List.of("AWS_*", "CLAUDE_CODE_USE_BEDROCK"),
                Optional.of("anthropic.apiKey"),
                List.of("--verbose", "--effort=high")));
  }

  @Test
  void invalidSettingsFailWithToe801() {
    final List<Map.Entry<Map<String, String>, String>> cases =
        List.of(
            Map.entry(Map.of(), "needs the setting model, e.g. claude-opus-5-6"),
            Map.entry(Map.of("model", "a&b"), "setting model is not a model ID: a&b"),
            Map.entry(Map.of("model", "--bare"), "setting model is not a model ID: --bare"),
            Map.entry(model("command", " "), "setting command must not be empty"),
            Map.entry(
                model("allowedTools", " , "),
                "setting allowedTools must be a comma-separated list of tool names such as"
                    + " Read,Write, not  , "),
            Map.entry(
                model("allowedTools", "Bash(rm -rf)"),
                "setting allowedTools must be a comma-separated list of tool names such as"
                    + " Read,Write, not Bash(rm -rf)"),
            Map.entry(model("bare", "yes"), "setting bare must be true or false, not yes"),
            Map.entry(
                model("maxTurns", "0"), "setting maxTurns must be a positive whole number, not 0"),
            Map.entry(
                model("maxTurns", "many"),
                "setting maxTurns must be a positive whole number, not many"),
            Map.entry(
                model("maxBudgetUsd", "lots"), "setting maxBudgetUsd must be a number, not lots"),
            Map.entry(model("maxBudgetUsd", "0"), "setting maxBudgetUsd must be positive, not 0"),
            Map.entry(
                model("passEnv", "AWS-KEY"),
                "setting passEnv must list environment variable names (a trailing * matches a"
                    + " prefix), not AWS-KEY"),
            Map.entry(
                model("extraArgs", "--name=%USERNAME%"),
                "setting extraArgs must not contain \" % ^ & | < > !: --name=%USERNAME%"),
            Map.entry(
                model("extraArgs", "--verbose --dangerously-skip-permissions"),
                "setting extraArgs must not contain --dangerously-skip-permissions, the adapter"
                    + " sets it"),
            Map.entry(
                model("extraArgs", "--Permission-Mode=bypassPermissions"),
                "setting extraArgs must not contain --Permission-Mode=bypassPermissions, the"
                    + " adapter sets it"));
    for (final Map.Entry<Map<String, String>, String> c : cases) {
      assertThatThrownBy(() -> ClaudeCodeSettings.parse(c.getKey()))
          .isInstanceOf(TestotterException.class)
          .hasMessage("the claude-code adapter " + c.getValue())
          .satisfies(e -> assertThat(((TestotterException) e).code()).isEqualTo("TOE-801"));
    }
  }

  @Test
  void bareIsTrueWhenSetSo() {
    assertThat(ClaudeCodeSettings.parse(Map.of("model", "m", "bare", " true ")).bare()).isTrue();
  }

  @Test
  void aFallbackModelCannotBypassTheModelSetting() {
    assertThatThrownBy(
            () -> ClaudeCodeSettings.parse(model("extraArgs", "--fallback-model claude-haiku")))
        .hasMessageContaining("must not contain --fallback-model");
  }

  private static Map<String, String> model(final String key, final String value) {
    return Map.of("model", "claude-opus-5-6", key, value);
  }
}
