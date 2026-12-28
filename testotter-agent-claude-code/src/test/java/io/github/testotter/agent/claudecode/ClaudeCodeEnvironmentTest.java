package io.github.testotter.agent.claudecode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assumptions.assumeThat;

import io.github.testotter.spi.agent.AgentResponse;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The CLI is found on PATH and gets only the allowlisted environment. */
class ClaudeCodeEnvironmentTest {

  @TempDir private Path tmp;
  private Harness h;

  @BeforeEach
  void createWorkDir() throws IOException {
    h = new Harness(tmp);
  }

  @Test
  void theDefaultCommandIsFoundOnPath() throws Exception {
    final Path bin = h.tmp.resolve("bin");
    FakeCli.write(bin, "ok", h.record, "Out.json");
    h.setPath(bin.toString());
    final Map<String, String> settings = h.settings("ok");
    settings.remove("command");

    final AgentResponse response = h.generate(settings, h.request("Out.json"));

    assertThat(response.outputFile()).contains(h.workDir.resolve("Out.json").toAbsolutePath());
  }

  @Test
  void theCliGetsOnlyAllowlistedVariablesTheSwitchesAndTheApiKey() throws Exception {
    final Map<String, String> settings = h.settings("ok");
    settings.put("passEnv", "AWS_*, LANG");
    settings.put("credential", "anthropic.apiKey");

    h.generate(settings, h.request("Out.json"));

    final String env = h.recorded("env.txt");
    assertThat(env)
        .contains("PATH=" + h.tmp.resolve("empty-bin") + "\n")
        .contains("AWS_REGION=eu-west-1\n", "AWS_PROFILE=dev\n")
        .contains("DISABLE_AUTOUPDATER=1\n", "CLAUDE_CODE_DISABLE_NONESSENTIAL_TRAFFIC=1\n")
        .contains("ANTHROPIC_API_KEY=" + Harness.KEY + "\n")
        .doesNotContain("SECRET_TOKEN");
    assertThat(h.recorded("args.txt")).doesNotContain(Harness.KEY);
  }

  @Test
  void onPosixAVariableWhoseNameDiffersInCaseIsNotPassed() throws Exception {
    assumeThat(FakeCli.WINDOWS).as("names ignore case on Windows").isFalse();
    h.environment.put("Lang", "x");
    final Map<String, String> settings = h.settings("ok");
    settings.put("passEnv", "lang");

    h.generate(settings, h.request("Out.json"));

    assertThat(h.recorded("env.txt")).doesNotContain("Lang=");
  }
}
