package io.github.testotter.agent.anthropic;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class JsonExtractionTest {

  @Test
  void aRawObjectIsReturnedAsWritten() {
    assertThat(JsonExtraction.firstObject("{\"a\": {\"b\": \"}\"}} trailing"))
        .isEqualTo("{\"a\": {\"b\": \"}\"}}");
  }

  @Test
  void aFencedObjectIsFound() {
    assertThat(JsonExtraction.firstObject("Sure:\n```json\n{\"status\":\"ok\"}\n```\n"))
        .isEqualTo("{\"status\":\"ok\"}");
  }

  @Test
  void bracesInProseAndBrokenCandidatesAreSkipped() {
    assertThat(
            JsonExtraction.firstObject(
                "Use {braces} and {\"x\": 1,} then {\"s\": \"a\\\"{\", \"n\": 2}"))
        .isEqualTo("{\"s\": \"a\\\"{\", \"n\": 2}");
  }

  @Test
  void textWithoutAnObjectIsReturnedWhole() {
    assertThat(JsonExtraction.firstObject("no json { here")).isEqualTo("no json { here");
    assertThat(JsonExtraction.firstObject("")).isEmpty();
    assertThat(JsonExtraction.firstObject("{\"a\": \"open")).isEqualTo("{\"a\": \"open");
  }
}
