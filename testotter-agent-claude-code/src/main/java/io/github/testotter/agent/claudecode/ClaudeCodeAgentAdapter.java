package io.github.testotter.agent.claudecode;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentKind;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.io.IOException;
import java.lang.System.Logger.Level;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.UnaryOperator;

/**
 * Runs the Claude Code CLI once per request in print mode, in a temporary copy of the request's
 * working directory, and reads back only the expected output file (LLD §14.1, §18).
 */
final class ClaudeCodeAgentAdapter implements AgentAdapter {

  private static final System.Logger LOG = System.getLogger(ClaudeCodeAgentAdapter.class.getName());

  private final ClaudeCodeSettings settings;
  private final CredentialProvider credentials;
  private final Map<String, String> environment;
  private final Platform platform;
  private final AtomicBoolean closed = new AtomicBoolean();
  private final AtomicReference<Process> running = new AtomicReference<>();
  private final AtomicReference<Path> lastCopy = new AtomicReference<>();

  ClaudeCodeAgentAdapter(
      final ClaudeCodeSettings settings,
      final CredentialProvider credentials,
      final Map<String, String> environment,
      final Platform platform) {
    this.settings = settings;
    this.credentials = credentials;
    this.environment = Map.copyOf(environment);
    this.platform = platform;
  }

  @Override
  public String id() {
    return ClaudeCodeAgentAdapterFactory.EXTENSION_ID;
  }

  @Override
  public AgentKind kind() {
    return AgentKind.CLI_AGENT;
  }

  @Override
  public AgentResponse generate(final AgentRequest request) throws AgentException {
    if (closed.get()) {
      throw new IllegalStateException("the claude-code adapter is closed");
    }
    final long deadline = System.nanoTime() + request.timeout().toNanos();
    final Path workDir = request.workDir().toAbsolutePath().normalize();
    final Path output = request.expectedOutputFile().toAbsolutePath().normalize();
    if (!output.startsWith(workDir) || output.equals(workDir)) {
      throw new AgentException(
          "the expected output file " + output + " is not inside the working directory " + workDir,
          null);
    }
    final Path relative = workDir.relativize(output);
    final Optional<Credential> key = key();
    final UnaryOperator<String> mask = masking(key);
    final Map<String, String> env = Invocation.environment(environment, settings, platform, key);
    final Path executable = platform.resolve(settings.command(), env);
    try (WorkingCopy copy = WorkingCopy.create(workDir, relative)) {
      lastCopy.set(copy.root());
      final List<String> arguments = Invocation.arguments(settings, copy, request);
      platform.checkArguments(executable, arguments);
      final int exit = run(executable, arguments, env, copy, request, deadline);
      final CliResult result =
          CliResult.checked(copy.metaText("stdout.json"), copy.metaText("stderr.txt"), exit, mask);
      final byte[] bytes = copy.readOutput(relative);
      write(output, bytes);
      LOG.log(
          Level.DEBUG,
          "claude-code call: {0} turns, {1} input and {2} output tokens, {3} USD, models {4}",
          result.turns(),
          result.inputTokens(),
          result.outputTokens(),
          result.costUsd(),
          result.models());
      return new AgentResponse(
          new String(bytes, StandardCharsets.UTF_8),
          Optional.of(output),
          new Usage(result.inputTokens(), result.outputTokens(), result.costUsd()),
          settings.model());
    }
  }

  private Optional<Credential> key() throws AgentException {
    if (settings.credential().isEmpty()) {
      return Optional.empty();
    }
    final String name = settings.credential().get();
    final Optional<Credential> key = credentials.resolve(name);
    if (key.isEmpty()) {
      throw new AgentException(
          "no credential "
              + name
              + " for the claude-code adapter: configure a credential provider or remove the"
              + " setting credential",
          null);
    }
    return key;
  }

  // Keeps the interrupt flag when the wait is interrupted.
  @SuppressWarnings("PMD.DoNotUseThreads")
  private int run(
      final Path executable,
      final List<String> arguments,
      final Map<String, String> env,
      final WorkingCopy copy,
      final AgentRequest request,
      final long deadline)
      throws AgentException {
    final List<String> command = new ArrayList<>();
    command.add(executable.toString());
    command.addAll(arguments);
    final ProcessBuilder builder =
        new ProcessBuilder(command)
            .directory(copy.work().toFile())
            .redirectInput(copy.meta("user-prompt.md").toFile())
            .redirectOutput(copy.meta("stdout.json").toFile())
            .redirectError(copy.meta("stderr.txt").toFile());
    builder.environment().clear();
    builder.environment().putAll(env);
    final String timedOut = "claude-code call timed out after " + request.timeout();
    if (deadline - System.nanoTime() <= 0) {
      throw new AgentException(timedOut, null);
    }
    final Process process;
    try {
      process = builder.start();
    } catch (final IOException e) {
      throw new AgentException("cannot start " + executable + ": " + e.getMessage(), e);
    }
    running.set(process);
    try {
      if (!process.waitFor(deadline - System.nanoTime(), TimeUnit.NANOSECONDS)) {
        Processes.stop(process);
        throw new AgentException(timedOut, null);
      }
      return process.exitValue();
    } catch (final InterruptedException e) {
      Processes.stop(process);
      Thread.currentThread().interrupt();
      throw new AgentException("claude-code call interrupted", e);
    } finally {
      running.set(null);
    }
  }

  private static void write(final Path output, final byte[] bytes) throws AgentException {
    try {
      Files.createDirectories(output.getParent());
      Files.write(output, bytes);
    } catch (final IOException e) {
      throw new AgentException("cannot write " + output + ": " + e.getMessage(), e);
    }
  }

  /**
   * Tells whether no CLI process runs and the last working copy is deleted, for the contract test.
   *
   * @return whether the resources are released
   */
  boolean released() {
    final Path copy = lastCopy.get();
    return running.get() == null
        && (copy == null || !Files.exists(copy, LinkOption.NOFOLLOW_LINKS));
  }

  @Override
  public void close() {
    if (closed.compareAndSet(false, true)) {
      final Process process = running.getAndSet(null);
      if (process != null) {
        Processes.stop(process);
      }
    }
  }

  @Override
  public String toString() {
    return "claude-code agent adapter (" + settings.model() + ", " + settings.command() + ")";
  }

  /** Masks the API key in messages that quote the CLI's output. */
  private static UnaryOperator<String> masking(final Optional<Credential> key) {
    return message ->
        key.map(Credential::secret)
            .filter(secret -> !secret.isEmpty())
            .map(secret -> message.replace(secret, "***"))
            .orElse(message);
  }
}
