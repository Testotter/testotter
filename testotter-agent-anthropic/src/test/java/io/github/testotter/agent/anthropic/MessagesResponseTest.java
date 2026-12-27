package io.github.testotter.agent.anthropic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.spi.agent.AgentException;
import org.junit.jupiter.api.Test;

class MessagesResponseTest {

  @Test
  void aTruncatedAnswerFails() {
    assertThatThrownBy(() -> MessagesApi.answer("{\"stop_reason\":\"max_tokens\"}", "m"))
        .isInstanceOf(AgentException.class)
        .hasMessage("the answer was cut off at max_tokens");
  }

  @Test
  void aRefusalFailsWithItsCategory() {
    assertThatThrownBy(() ->
            MessagesApi.answer(
                "{\"stop_reason\":\"refusal\",\"stop_details\":{\"category\":\"cyber\"}}", "m"))
        .isInstanceOf(AgentException.class)
        .hasMessage("the model refused the request (cyber)");
    assertThatThrownBy(() -> MessagesApi.answer("{\"stop_reason\":\"refusal\"}", "m"))
        .hasMessage("the model refused the request (no category)");
  }

  @Test
  void anotherStopReasonOrAMalformedBodyFails() {
    assertThatThrownBy(() -> MessagesApi.answer("{\"stop_reason\":\"tool_use\"}", "m"))
        .isInstanceOf(AgentException.class)
        .hasMessage("unexpected stop_reason \"tool_use\"");
    assertThatThrownBy(() -> MessagesApi.answer("{", "m"))
        .isInstanceOf(AgentException.class)
        .hasMessageStartingWith("malformed Messages API response: ");
  }

  @Test
  void aStopSequenceAnswerWithoutModelOrUsageUsesDefaults() throws AgentException {
    final MessagesApi.Answer answer =
        MessagesApi.answer(
            "{\"stop_reason\":\"stop_sequence\",\"content\":[{\"type\":\"text\",\"text\":\"a\"},"
                + "{\"type\":\"text\",\"text\":\"b\"}]}",
            "requested");

    assertThat(answer).isEqualTo(new MessagesApi.Answer("ab", "requested", 0, 0));
  }

  @Test
  void errorsAreDescribedFromTheirBody() {
    assertThat(MessagesApi.error(500, "{\"error\":{}}"))
        .isEqualTo("HTTP 500 unknown_error: no message");
    assertThat(MessagesApi.error(503, "<html>")).isEqualTo("HTTP 503 unreadable error body");
  }

  @Test
  void anEmptySystemPromptIsLeftOut() {
    final AnthropicSettings settings =
        AnthropicSettings.parse(java.util.Map.of("model", "claude-haiku-5-5"));
    final String body =
        MessagesApi.body(
            settings,
            new io.github.testotter.spi.agent.AgentRequest(
                "",
                "hi",
                java.nio.file.Path.of("w"),
                java.nio.file.Path.of("w/O.java"),
                10,
                java.time.Duration.ofSeconds(1),
                java.util.Map.of()));

    assertThat(body)
        .isEqualTo(
            "{\"model\":\"claude-haiku-5-5\",\"max_tokens\":10,"
                + "\"messages\":[{\"role\":\"user\",\"content\":\"hi\"}]}");
  }
}
