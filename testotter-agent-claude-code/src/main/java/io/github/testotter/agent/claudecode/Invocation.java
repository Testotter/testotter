package io.github.testotter.agent.claudecode;

import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.credentials.Credential;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** The pinned arguments and the environment of one CLI run (LLD §14.1, §18). */
final class Invocation {

  /** The prompt argument; the user prompt itself is passed on standard input. */
  static final String PROMPT_ARGUMENT = "Follow the instructions on standard input.";

  /** Variables of the caller's environment that the CLI process always gets. */
  static final Set<String> BASE_ENVIRONMENT =
      Set.of(
          "PATH",
          "PATHEXT",
          "HOME",
          "USERPROFILE",
          "SYSTEMROOT",
          "COMSPEC",
          "TEMP",
          "TMP",
          "TMPDIR",
          "LANG",
          "LC_ALL");

  private Invocation() {}

  /** The base variables, the {@code passEnv} ones, the CI switches and the API key. */
  static Map<String, String> environment(
      final Map<String, String> environment,
      final ClaudeCodeSettings settings,
      final Platform platform,
      final Optional<Credential> key) {
    final Map<String, String> env = platform.environmentMap();
    for (final Map.Entry<String, String> variable : environment.entrySet()) {
      if (passed(variable.getKey(), settings, platform)) {
        env.put(variable.getKey(), variable.getValue());
      }
    }
    env.put("DISABLE_AUTOUPDATER", "1");
    env.put("CLAUDE_CODE_DISABLE_NONESSENTIAL_TRAFFIC", "1");
    key.ifPresent(k -> env.put("ANTHROPIC_API_KEY", k.secret()));
    return env;
  }

  private static boolean passed(
      final String name, final ClaudeCodeSettings settings, final Platform platform) {
    final String upper = name.toUpperCase(Locale.ROOT);
    if (BASE_ENVIRONMENT.contains(upper) && (platform.windows() || upper.equals(name))) {
      return true;
    }
    for (final String pattern : settings.passEnv()) {
      final boolean prefix = pattern.endsWith("*");
      final String stem = prefix ? pattern.substring(0, pattern.length() - 1) : pattern;
      final String candidate = platform.windows() ? upper : name;
      final String wanted = platform.windows() ? stem.toUpperCase(Locale.ROOT) : stem;
      if (prefix ? candidate.startsWith(wanted) : candidate.equals(wanted)) {
        return true;
      }
    }
    return false;
  }

  /** The pinned arguments, then {@code extraArgs}; also writes the files they name. */
  static List<String> arguments(
      final ClaudeCodeSettings settings, final WorkingCopy copy, final AgentRequest request)
      throws AgentException {
    final String tools = String.join(",", settings.allowedTools());
    final List<String> arguments = new ArrayList<>();
    arguments.add("-p");
    arguments.add(PROMPT_ARGUMENT);
    arguments.addAll(List.of("--output-format", "json", "--permission-mode", "dontAsk"));
    arguments.addAll(List.of("--tools", tools, "--allowedTools", tools));
    final Path mcp = copy.meta("mcp.json");
    arguments.addAll(List.of("--strict-mcp-config", "--mcp-config", mcp.toString()));
    arguments.add("--no-session-persistence");
    arguments.add("--disable-slash-commands");
    if (settings.bare()) {
      arguments.add("--bare");
    }
    writeMeta(mcp, "{\"mcpServers\":{}}");
    if (!request.systemPrompt().isEmpty()) {
      final Path system = copy.meta("system-prompt.md");
      writeMeta(system, request.systemPrompt());
      arguments.addAll(List.of("--append-system-prompt-file", system.toString()));
    }
    arguments.addAll(List.of("--max-turns", Integer.toString(settings.maxTurns())));
    settings
        .maxBudgetUsd()
        .ifPresent(b -> arguments.addAll(List.of("--max-budget-usd", b.toPlainString())));
    arguments.addAll(List.of("--model", settings.model()));
    arguments.addAll(settings.extraArgs());
    writeMeta(copy.meta("user-prompt.md"), request.userPrompt());
    return arguments;
  }

  private static void writeMeta(final Path file, final String text) throws AgentException {
    try {
      Files.writeString(file, text, StandardCharsets.UTF_8);
    } catch (final IOException e) {
      throw new AgentException("cannot write " + file + ": " + e.getMessage(), e);
    }
  }
}
