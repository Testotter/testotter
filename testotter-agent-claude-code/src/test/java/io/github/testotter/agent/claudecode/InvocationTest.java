package io.github.testotter.agent.claudecode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentRequest;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InvocationTest {

  @TempDir private Path tmp;

  @Test
  void onWindowsVariableNamesAndPassEnvPatternsIgnoreCase() {
    final ClaudeCodeSettings settings =
        ClaudeCodeSettings.parse(Map.of("model", "m", "passEnv", "aws_*,Claude_Code_Use_Bedrock"));

    final Map<String, String> env =
        Invocation.environment(
            Map.of(
                "Path", "C:\\bin",
                "SystemRoot", "C:\\Windows",
                "Aws_Region", "eu-west-1",
                "CLAUDE_CODE_USE_BEDROCK", "1",
                "OTHER", "x"),
            settings,
            new Platform(true),
            Optional.empty());

    assertThat(env)
        .containsEntry("PATH", "C:\\bin")
        .containsEntry("SYSTEMROOT", "C:\\Windows")
        .containsEntry("AWS_REGION", "eu-west-1")
        .containsEntry("claude_code_use_bedrock", "1")
        .doesNotContainKey("OTHER")
        .doesNotContainKey("ANTHROPIC_API_KEY");
  }

  @Test
  void onPosixPassEnvMatchesExactNames() {
    final ClaudeCodeSettings settings =
        ClaudeCodeSettings.parse(Map.of("model", "m", "passEnv", "aws_*,LANG"));

    final Map<String, String> env =
        Invocation.environment(
            Map.of("AWS_REGION", "eu-west-1", "aws_x", "1", "LANG", "C", "lang", "c"),
            settings,
            new Platform(false),
            Optional.empty());

    assertThat(env).containsKeys("aws_x", "LANG").doesNotContainKeys("AWS_REGION", "lang");
  }

  @Test
  void aMetaFileThatCannotBeWrittenFails() throws Exception {
    try (WorkingCopy copy = WorkingCopy.create(tmp.resolve("missing"), Path.of("Out.json"))) {
      Files.delete(copy.meta("x").getParent());

      assertThatThrownBy(() ->
              Invocation.arguments(
                  ClaudeCodeSettings.parse(Map.of("model", "m")),
                  copy,
                  new AgentRequest(
                      "", "u", tmp, tmp.resolve("Out.json"), 1, Duration.ofSeconds(1), Map.of())))
          .isInstanceOf(AgentException.class)
          .hasMessageStartingWith("cannot write ");
    }
  }
}
