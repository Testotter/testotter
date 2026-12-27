package io.github.testotter.cli;

import io.github.testotter.engine.policy.PolicyChain;
import io.github.testotter.model.TestotterException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Objects;
import java.util.Set;
import picocli.CommandLine;

/**
 * The {@code testotter} command line (LLD §27).
 *
 * <p>Exit codes: {@code 0} ok, {@code 1} the result failed, {@code 2} usage or configuration error
 * (any {@link TestotterException} but a policy denial), {@code 3} blocked by policy ({@code
 * TOE-401}), {@code 4} internal error.
 */
public final class TestotterCli {

  /** Exit code of a usage or configuration error. */
  public static final int CONFIGURATION_ERROR = 2;

  /** Exit code of an operation a policy enforcer denied. */
  public static final int BLOCKED_BY_POLICY = 3;

  /** Exit code of an unexpected error. */
  public static final int INTERNAL_ERROR = 4;

  private final Clock clock;
  private final Path workingDir;

  /**
   * Creates the command line.
   *
   * @param clock the engine clock
   * @param workingDir the directory relative path options are resolved against
   */
  public TestotterCli(final Clock clock, final Path workingDir) {
    this.clock = Objects.requireNonNull(clock, "clock");
    this.workingDir = workingDir.toAbsolutePath().normalize();
  }

  /**
   * Runs the command line of the JVM and exits with its exit code.
   *
   * @param args the arguments
   */
  // The writers wrap the process streams, which must stay open until the JVM exits; execute()
  // flushes them (Error Prone ClosingStandardOutputStreams forbids closing them).
  @SuppressWarnings("PMD.CloseResource")
  public static void main(final String[] args) {
    final PrintWriter out =
        new PrintWriter(new OutputStreamWriter(System.out, StandardCharsets.UTF_8));
    final PrintWriter err =
        new PrintWriter(new OutputStreamWriter(System.err, StandardCharsets.UTF_8));
    System.exit(new TestotterCli(Clock.systemUTC(), Path.of("")).execute(args, out, err));
  }

  /**
   * Runs a command.
   *
   * @param args the arguments
   * @param stdout standard output
   * @param stderr standard error
   * @return the exit code
   */
  public int execute(final String[] args, final PrintWriter stdout, final PrintWriter stderr) {
    final PrintWriter out = new PrintWriter(new LfWriter(stdout));
    final PrintWriter err = new PrintWriter(new LfWriter(stderr));
    final CommandLine commandLine =
        new CommandLine(new RootCommand(new CliContext(out, err, clock, workingDir)))
            .setCaseInsensitiveEnumValuesAllowed(true)
            // No ANSI colours: picocli would enable them on some terminals and OSes only, and the
            // output must be identical everywhere (AGENTS.md).
            .setColorScheme(CommandLine.Help.defaultColorScheme(CommandLine.Help.Ansi.OFF))
            .setOut(out)
            .setErr(err)
            .setExecutionExceptionHandler((e, command, parsed) -> failure(e, err));
    final int code = commandLine.execute(args);
    out.flush();
    err.flush();
    return code;
  }

  /** Prints an exception and maps it to its exit code. */
  static int failure(final Exception e, final PrintWriter err) {
    if (e instanceof TestotterException failure) {
      err.print("error: " + failure.getMessage() + " [" + failure.code() + "]\n");
      err.print("hint: " + failure.hint() + "\n");
      return PolicyChain.DENIED.equals(failure.code()) ? BLOCKED_BY_POLICY : CONFIGURATION_ERROR;
    }
    err.print("internal error: " + trace(e));
    return INTERNAL_ERROR;
  }

  /** The stack trace of an exception and its causes, with {@code \n} line breaks on every OS. */
  static String trace(final Throwable e) {
    final StringBuilder out = new StringBuilder(1024);
    final Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
    String prefix = "";
    for (Throwable t = e; t != null && seen.add(t); t = t.getCause()) {
      out.append(prefix).append(t).append('\n');
      for (final StackTraceElement element : t.getStackTrace()) {
        out.append("\tat ").append(element).append('\n');
      }
      prefix = "Caused by: ";
    }
    return out.toString();
  }
}
