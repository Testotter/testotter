package io.github.testotter.agent.claudecode;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentKind;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.agent.Usage;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Runs against a fake CLI: pinned arguments, prompts, environment, working copy, usage. */
class ClaudeCodeAgentAdapterTest {

  @TempDir private Path tmp;
  private Harness h;

  @BeforeEach
  void createWorkDir() throws IOException {
    h = new Harness(tmp);
  }

  @Test
  void pinnedArgumentsMatchTheGoldenFile() throws Exception {
    final AgentResponse response = h.generate(h.settings("ok"), h.request("Out.json"));

    assertThat(response.rawText()).isEqualTo(FakeClaude.OUTPUT);
    final List<String> args = recordedArguments();
    final String meta = Path.of(args.get(args.indexOf("--mcp-config") + 1)).getParent().toString();
    final String actual = String.join("\n", args).replace(meta, "<meta>").replace('\\', '/') + "\n";
    assertThat(actual).isEqualTo(golden("arguments.txt"));
  }

  @Test
  void optionalArgumentsFollowTheSettings() throws Exception {
    final Map<String, String> settings = h.settings("ok");
    settings.put("bare", "false");
    settings.put("allowedTools", "Read, Write");
    settings.put("maxTurns", "5");
    settings.put("maxBudgetUsd", "0.50");
    settings.put("extraArgs", " --verbose  --effort high ");

    h.generate(settings, h.request("", "Write it.", "Out.json", Duration.ofSeconds(30)));

    final List<String> args = recordedArguments();
    assertThat(args)
        .doesNotContain("--bare", "--append-system-prompt-file")
        .containsSequence("--tools", "Read,Write", "--allowedTools", "Read,Write")
        .containsSequence("--max-turns", "5", "--max-budget-usd", "0.50")
        .endsWith("--model", "claude-opus-5-6", "--verbose", "--effort", "high");
  }

  @Test
  void theUserPromptGoesToStandardInputAndTheSystemPromptToAFileOutsideTheCopy() throws Exception {
    h.generate(
        h.settings("ok"),
        h.request("You write tests.", "Write REFUND-003.", "Out.json", Duration.ofSeconds(30)));

    assertThat(h.recorded("stdin.txt")).isEqualTo("Write REFUND-003.");
    assertThat(h.recorded("system.txt")).isEqualTo("You write tests.");
    final List<String> args = recordedArguments();
    assertThat(args.subList(0, 2)).containsExactly("-p", Invocation.PROMPT_ARGUMENT);
    final Path systemFile = Path.of(args.get(args.indexOf("--append-system-prompt-file") + 1));
    assertThat(systemFile.startsWith(Path.of(h.recorded("cwd.txt")))).isFalse();
  }

  @Test
  void theCliRunsInACopyWithoutLinksOrAStaleOutputThatIsDeletedAfterwards() throws Exception {
    Files.writeString(h.workDir.resolve("Out.json"), "stale");
    FakeCli.link(h.workDir.resolve("link.txt"), h.tmp.resolve("secret.txt"));

    final AgentResponse response = h.generate(h.settings("ok"), h.request("Out.json"));

    final Path cwd = Path.of(h.recorded("cwd.txt"));
    assertThat(cwd).isNotEqualTo(h.workDir.toAbsolutePath());
    assertThat(h.recorded("files.txt").split("\n"))
        .contains("src/main/java/com/acme/Refund.java")
        .doesNotContain("Out.json", "link.txt");
    assertThat(cwd.getParent()).doesNotExist();
    assertThat(Files.readString(h.workDir.resolve("Out.json"))).isEqualTo(FakeClaude.OUTPUT);
    assertThat(response.outputFile()).contains(h.workDir.resolve("Out.json").toAbsolutePath());
  }

  @Test
  void usageSumsEveryModelAndTheModelIdIsTheSetting() throws Exception {
    final AgentResponse response = h.generate(h.settings("ok"), h.request("Out.json"));

    assertThat(response.usage()).isEqualTo(new Usage(145, 22, new BigDecimal("0.0123")));
    assertThat(response.modelId()).isEqualTo("claude-opus-5-6");
  }

  @Test
  void theAdapterDescribesItselfWithoutSecrets() {
    try (AgentAdapter adapter = h.factory().create(h.settings("ok"), h.credentials())) {
      assertThat(adapter.id()).isEqualTo("claude-code");
      assertThat(adapter.kind()).isEqualTo(AgentKind.CLI_AGENT);
      assertThat(adapter)
          .hasToString(
              "claude-code agent adapter (claude-opus-5-6, "
                  + h.settings("ok").get("command")
                  + ")");
    }
  }

  private List<String> recordedArguments() throws IOException {
    return List.of(h.recorded("args.txt").split("\n", -1));
  }

  private static String golden(final String name) throws IOException {
    try (InputStream in = ClaudeCodeAgentAdapterTest.class.getResourceAsStream("/golden/" + name)) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
