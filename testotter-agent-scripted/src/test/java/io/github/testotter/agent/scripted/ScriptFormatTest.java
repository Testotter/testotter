package io.github.testotter.agent.scripted;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.spi.agent.AgentException;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScriptFormatTest {

  @TempDir private Path workDir;

  private ScriptRunner scripts() {
    return new ScriptRunner(workDir);
  }

  @Test
  void malformedScriptsAreReportedWithTheFileAndTheProblem() throws IOException {
    final Map<String, String> scripts =
        Map.of(
            "{", "",
            "[]", "expected an object with \"response\"",
            "{\"usage\":{}}", "expected an object with \"response\"",
            "{\"response\":{},\"usage\":1}", "\"usage\" must be an object",
            "{\"response\":{},\"usage\":{\"inputTokens\":1.5}}",
                "\"inputTokens\" must be a whole number",
            "{\"response\":{},\"usage\":{\"costUsd\":true}}", "\"costUsd\" must be a number",
            "{\"response\":{},\"usage\":{\"outputTokens\":-1}}", "usage must not be negative",
            "{\"response\":{},\"modelId\":7}", "\"modelId\" must be a string",
            "{\"response\":{},\"usage\":{\"costUsd\":\"x\"}}", "");
    int attempt = 0;
    for (final Map.Entry<String, String> script : scripts.entrySet()) {
      attempt++;
      ScriptRunner.write(
          scripts().scriptDir().resolve("BAD-001." + attempt + ".json"), script.getKey());
      final String number = Integer.toString(attempt);

      assertThatThrownBy(() -> scripts().generate(Map.of(), "BAD-001", number))
          .as(script.getKey())
          .isInstanceOf(AgentException.class)
          .hasMessageContaining("malformed scripted response ")
          .hasMessageContaining("BAD-001." + attempt + ".json: " + script.getValue());
    }
  }
}
