package io.github.testotter.agent.claudecode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.spi.agent.AgentException;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class CliResultTest {

  @Test
  void aSuccessfulResultSumsTokensOverEveryModel() throws AgentException {
    final CliResult result = CliResult.parse(FakeClaude.SUCCESS);

    assertThat(result)
        .isEqualTo(
            new CliResult(
                "success",
                false,
                "done",
                2,
                145,
                22,
                new BigDecimal("0.0123"),
                List.of("claude-opus-5-6", "claude-haiku-4-5")));
    assertThat(result.succeeded()).isTrue();
  }

  @Test
  void withoutModelUsageTheUsageObjectCounts() throws AgentException {
    final CliResult result =
        CliResult.parse(
            "{\"type\":\"result\",\"subtype\":\"success\",\"total_cost_usd\":0,\"usage\":"
                + "{\"input_tokens\":3,\"cache_creation_input_tokens\":4,"
                + "\"cache_read_input_tokens\":5,\"output_tokens\":6},\"modelUsage\":{}}");

    assertThat(result.inputTokens()).isEqualTo(12);
    assertThat(result.outputTokens()).isEqualTo(6);
    assertThat(result.models()).isEmpty();
  }

  @Test
  void anArrayOfMessagesUsesItsLastResult() throws AgentException {
    final CliResult result =
        CliResult.parse(
            "[{\"type\":\"system\"},{\"type\":\"result\",\"subtype\":\"success\","
                + "\"total_cost_usd\":1},{\"type\":\"result\",\"subtype\":\"error_max_turns\","
                + "\"is_error\":true,\"total_cost_usd\":2,\"errors\":[\"a\",\"b\"]},"
                + "{\"type\":\"user\"}]");

    assertThat(result.subtype()).isEqualTo("error_max_turns");
    assertThat(result.detail()).isEqualTo("a; b");
    assertThat(result.costUsd()).isEqualByComparingTo("2");
    assertThat(result.succeeded()).isFalse();
  }

  @Test
  void anErrorSubtypeOrFlagIsNotASuccess() throws AgentException {
    assertThat(
            CliResult.parse(
                    "{\"type\":\"result\",\"subtype\":\"error_during_execution\","
                        + "\"total_cost_usd\":0}")
                .succeeded())
        .isFalse();
    assertThat(
            CliResult.parse(
                    "{\"type\":\"result\",\"subtype\":\"success\",\"is_error\":true,"
                        + "\"total_cost_usd\":0}")
                .succeeded())
        .isFalse();
  }

  @Test
  void outputWithoutAValidResultIsRejected() {
    final List<List<String>> cases =
        List.of(
            List.of("not json", "claude-code printed no JSON result"),
            List.of("{\"type\":\"assistant\"}", "claude-code printed no JSON result"),
            List.of("[{\"type\":\"user\"}]", "claude-code printed no JSON result"),
            List.of("\"text\"", "claude-code printed no JSON result"),
            List.of(
                "{\"type\":\"result\",\"subtype\":\"success\"}",
                "claude-code printed a result without total_cost_usd"),
            List.of(
                "{\"type\":\"result\",\"total_cost_usd\":-1}",
                "claude-code printed a result without total_cost_usd"),
            List.of(
                "{\"type\":\"result\",\"total_cost_usd\":1,\"usage\":{\"output_tokens\":-3}}",
                "claude-code printed a negative output_tokens"));
    for (final List<String> c : cases) {
      assertThatThrownBy(() -> CliResult.parse(c.get(0)))
          .isInstanceOf(AgentException.class)
          .hasMessage(c.get(1));
    }
  }

  @Test
  void checkedReturnsASuccessfulResult() throws AgentException {
    assertThat(CliResult.checked(FakeClaude.SUCCESS, "", 0, m -> m).turns()).isEqualTo(2);
  }

  @Test
  void checkedReportsWhatFailed() {
    final String noSubtype = "{\"type\":\"result\",\"total_cost_usd\":0}";
    final String longText = "y".repeat(2500) + "END";
    assertThatThrownBy(() -> CliResult.checked("", "", 0, m -> m))
        .hasMessage("claude-code printed no JSON result");
    assertThatThrownBy(() -> CliResult.checked("", " boom \n", 0, m -> m))
        .hasMessage("claude-code printed no JSON result: boom");
    assertThatThrownBy(() -> CliResult.checked(FakeClaude.SUCCESS, "", 3, m -> m))
        .hasMessage("claude-code failed (success, exit 3): done");
    assertThatThrownBy(() -> CliResult.checked(noSubtype, "stderr text", 0, m -> m))
        .hasMessage("claude-code failed (no subtype, exit 0): stderr text");
    assertThatThrownBy(() -> CliResult.checked("", longText, 1, m -> m.replace("END", "***")))
        .hasMessage("claude-code exited with 1: …" + "y".repeat(1997) + "***");
  }
}
