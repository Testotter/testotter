package io.github.testotter.agent.claudecode;

import io.github.testotter.model.TestotterException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The settings of the {@code claude-code} adapter (LLD §14.1).
 *
 * @param command the CLI command, a name looked up on {@code PATH} or a path
 * @param model the model ID, required
 * @param allowedTools the built-in tools the agent may use, without asking
 * @param bare whether the CLI runs with {@code --bare}
 * @param maxTurns the {@code --max-turns} limit
 * @param maxBudgetUsd the {@code --max-budget-usd} limit, sent only when set
 * @param passEnv names of environment variables passed to the CLI; a trailing {@code *} matches a
 *     prefix
 * @param credential the credential name passed as {@code ANTHROPIC_API_KEY}, if set
 * @param extraArgs further CLI arguments, appended after the pinned ones
 */
record ClaudeCodeSettings(
    String command,
    String model,
    List<String> allowedTools,
    boolean bare,
    int maxTurns,
    Optional<BigDecimal> maxBudgetUsd,
    List<String> passEnv,
    Optional<String> credential,
    List<String> extraArgs) {

  static final String DEFAULT_COMMAND = "claude";
  static final List<String> DEFAULT_TOOLS = List.of("Read", "Write", "Edit", "Glob", "Grep");
  static final int DEFAULT_MAX_TURNS = 20;

  private static final Pattern TOOL = Pattern.compile("[A-Za-z][A-Za-z0-9_]*");
  private static final Pattern ENV_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*\\*?");

  /**
   * Flags the adapter pins or that would defeat its isolation; {@code extraArgs} must not contain
   * them.
   */
  private static final Set<String> RESERVED =
      Set.of(
          "-p",
          "--print",
          "-c",
          "--continue",
          "-r",
          "--resume",
          "--output-format",
          "--input-format",
          "--permission-mode",
          "--permission-prompt-tool",
          "--dangerously-skip-permissions",
          "--allow-dangerously-skip-permissions",
          "--tools",
          "--allowedtools",
          "--allowed-tools",
          "--disallowedtools",
          "--disallowed-tools",
          "--add-dir",
          "--mcp-config",
          "--strict-mcp-config",
          "--settings",
          "--setting-sources",
          "--model",
          "--fallback-model",
          "--bare",
          "--system-prompt",
          "--system-prompt-file",
          "--append-system-prompt",
          "--append-system-prompt-file",
          "--max-turns",
          "--max-budget-usd",
          "--no-session-persistence",
          "--disable-slash-commands");

  /** Copies the lists. */
  ClaudeCodeSettings {
    allowedTools = List.copyOf(allowedTools);
    passEnv = List.copyOf(passEnv);
    extraArgs = List.copyOf(extraArgs);
  }

  /**
   * Reads and checks the settings.
   *
   * @param settings the adapter settings from {@code testotter.yaml}
   * @return the settings
   * @throws TestotterException {@code TOE-801} for a missing or invalid setting
   */
  static ClaudeCodeSettings parse(final Map<String, String> settings) {
    final String model = settings.getOrDefault("model", "").strip();
    if (model.isEmpty()) {
      throw invalid("needs the setting model, e.g. claude-opus-5-6");
    }
    if (Platform.SHELL_CHARACTERS.matcher(model).find() || model.startsWith("-")) {
      throw invalid("setting model is not a model ID: " + model);
    }
    final String command = settings.getOrDefault("command", DEFAULT_COMMAND).strip();
    if (command.isEmpty()) {
      throw invalid("setting command must not be empty");
    }
    final String credential = settings.getOrDefault("credential", "").strip();
    return new ClaudeCodeSettings(
        command,
        model,
        tools(settings.get("allowedTools")),
        bare(settings.get("bare")),
        maxTurns(settings.get("maxTurns")),
        Optional.ofNullable(settings.get("maxBudgetUsd")).map(ClaudeCodeSettings::budget),
        passEnv(settings.getOrDefault("passEnv", "")),
        credential.isEmpty() ? Optional.empty() : Optional.of(credential),
        extraArgs(settings.getOrDefault("extraArgs", "")));
  }

  private static List<String> tools(final String value) {
    if (value == null) {
      return DEFAULT_TOOLS;
    }
    final List<String> tools = list(value);
    if (tools.isEmpty() || !tools.stream().allMatch(t -> TOOL.matcher(t).matches())) {
      throw invalid(
          "setting allowedTools must be a comma-separated list of tool names such as"
              + " Read,Write, not "
              + value);
    }
    return tools;
  }

  private static boolean bare(final String value) {
    if (value == null) {
      return true;
    }
    return switch (value.strip()) {
      case "true" -> true;
      case "false" -> false;
      default -> throw invalid("setting bare must be true or false, not " + value);
    };
  }

  private static int maxTurns(final String value) {
    if (value == null) {
      return DEFAULT_MAX_TURNS;
    }
    try {
      final int turns = Integer.parseInt(value.strip());
      if (turns > 0) {
        return turns;
      }
    } catch (final NumberFormatException e) {
      // Reported below.
    }
    throw invalid("setting maxTurns must be a positive whole number, not " + value);
  }

  private static BigDecimal budget(final String value) {
    final BigDecimal budget;
    try {
      budget = new BigDecimal(value.strip());
    } catch (final NumberFormatException e) {
      throw invalid("setting maxBudgetUsd must be a number, not " + value, e);
    }
    if (budget.signum() <= 0) {
      throw invalid("setting maxBudgetUsd must be positive, not " + value);
    }
    return budget;
  }

  private static List<String> passEnv(final String value) {
    final List<String> names = list(value);
    for (final String name : names) {
      if (!ENV_NAME.matcher(name).matches()) {
        throw invalid(
            "setting passEnv must list environment variable names (a trailing * matches a"
                + " prefix), not "
                + name);
      }
    }
    return names;
  }

  private static List<String> extraArgs(final String value) {
    final List<String> args = new ArrayList<>();
    for (final String arg : value.strip().split("\\s+", -1)) {
      if (arg.isEmpty()) {
        continue;
      }
      if (Platform.SHELL_CHARACTERS.matcher(arg).find()) {
        throw invalid("setting extraArgs must not contain \" % ^ & | < > !: " + arg);
      }
      final String flag = arg.split("=", 2)[0].toLowerCase(Locale.ROOT);
      if (RESERVED.contains(flag)) {
        throw invalid("setting extraArgs must not contain " + arg + ", the adapter sets it");
      }
      args.add(arg);
    }
    return args;
  }

  private static List<String> list(final String value) {
    return Arrays.stream(value.split(",", -1))
        .map(String::strip)
        .filter(s -> !s.isEmpty())
        .toList();
  }

  private static TestotterException invalid(final String problem) {
    return invalid(problem, null);
  }

  private static TestotterException invalid(final String problem, final Throwable cause) {
    return new TestotterException(
        "TOE-801",
        "the claude-code adapter " + problem,
        "fix agent.generate.settings in testotter.yaml (LLD §14.1)",
        cause);
  }
}
