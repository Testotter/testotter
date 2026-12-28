package io.github.testotter.agent.claudecode;

import io.github.testotter.spi.agent.AgentException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * What the adapter does differently on Windows: finding the command on {@code PATH} with {@code
 * PATHEXT}, environment variable names that ignore case, and arguments that {@code cmd.exe} would
 * reinterpret (LLD §14.1).
 *
 * @param windows whether the platform is Windows
 */
record Platform(boolean windows) {

  private static final String DEFAULT_PATHEXT = ".COM;.EXE;.BAT;.CMD";

  /** Characters that {@code cmd.exe} interprets. */
  static final Pattern SHELL_CHARACTERS = Pattern.compile("[\"%^&|<>!\\r\\n]");

  /**
   * Returns the platform this JVM runs on.
   *
   * @return the current platform
   */
  static Platform current() {
    return new Platform(
        System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows"));
  }

  /**
   * Returns a map for environment variables: names ignore case on Windows.
   *
   * @return an empty, mutable map
   */
  Map<String, String> environmentMap() {
    return windows ? new TreeMap<>(String.CASE_INSENSITIVE_ORDER) : new TreeMap<>();
  }

  /**
   * Finds the executable of a command. A command with a path separator is taken as a path; any
   * other is looked up in the directories of {@code PATH}, on Windows with each {@code PATHEXT}
   * extension.
   *
   * @param command the {@code command} setting
   * @param environment the environment of the CLI process
   * @return the executable
   * @throws AgentException if no executable is found
   */
  Path resolve(final String command, final Map<String, String> environment) throws AgentException {
    if (command.contains("/") || command.contains("\\")) {
      final Path path = Path.of(command).toAbsolutePath();
      if (Files.isRegularFile(path)) {
        return path;
      }
      throw new AgentException("the claude-code command " + command + " does not exist", null);
    }
    final String path = environment.getOrDefault("PATH", "");
    for (final String dir : path.split(windows ? ";" : ":", -1)) {
      if (dir.isBlank()) {
        continue;
      }
      final Optional<Path> found = find(Path.of(dir.strip()), command, environment);
      if (found.isPresent()) {
        return found.get().toAbsolutePath();
      }
    }
    throw new AgentException(
        "cannot find the claude-code command "
            + command
            + " on PATH; install Claude Code or set agent.generate.settings.command",
        null);
  }

  private Optional<Path> find(
      final Path dir, final String command, final Map<String, String> environment) {
    final List<Path> candidates = new ArrayList<>();
    if (windows) {
      final String pathext = environment.getOrDefault("PATHEXT", DEFAULT_PATHEXT);
      for (final String ext : pathext.split(";", -1)) {
        if (!ext.isBlank()) {
          candidates.add(dir.resolve(command + ext.strip().toLowerCase(Locale.ROOT)));
        }
      }
    }
    candidates.add(dir.resolve(command));
    return candidates.stream()
        .filter(p -> Files.isRegularFile(p) && (windows || Files.isExecutable(p)))
        .findFirst();
  }

  /**
   * Checks that {@code cmd.exe} passes the arguments through unchanged: on Windows a {@code .cmd}
   * or {@code .bat} file runs through it, so no argument may contain {@code " % ^ & | < > !} or a
   * line break.
   *
   * @param executable the resolved executable
   * @param arguments the arguments
   * @throws AgentException if an argument is unsafe
   */
  void checkArguments(final Path executable, final List<String> arguments) throws AgentException {
    final String name = executable.getFileName().toString().toLowerCase(Locale.ROOT);
    if (!windows || !(name.endsWith(".cmd") || name.endsWith(".bat"))) {
      return;
    }
    for (final String argument : arguments) {
      if (SHELL_CHARACTERS.matcher(argument).find()) {
        throw new AgentException(
            "cannot pass the argument "
                + argument
                + " to "
                + executable.getFileName()
                + " through cmd.exe; move the temporary directory to a path without"
                + " \" % ^ & | < > !",
            null);
      }
    }
  }
}
