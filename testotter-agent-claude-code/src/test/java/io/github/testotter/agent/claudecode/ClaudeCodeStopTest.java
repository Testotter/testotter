package io.github.testotter.agent.claudecode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assumptions.assumeThat;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.Comparator;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The CLI is stopped, with its children, at the deadline, on close and on an interrupt. */
class ClaudeCodeStopTest {

  @TempDir private Path tmp;
  private Harness h;

  @BeforeEach
  void createWorkDir() throws IOException {
    h = new Harness(tmp);
  }

  @Test
  void anUnresponsiveCliIsStoppedWithItsChildrenAtTheDeadline() throws Exception {
    final long start = System.nanoTime();

    final Throwable failure =
        catchThrowable(() ->
            h.generate(
                h.settings("hangchild"), h.request("", "x", "Out.json", Duration.ofSeconds(3))));

    assertThat(failure)
        .isInstanceOf(AgentException.class)
        .hasMessage("claude-code call timed out after PT3S");
    assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(9));
    final long child = Long.parseLong(h.recorded("child.pid"));
    final Optional<Boolean> alive =
        ProcessHandle.of(child)
            .map(p -> p.onExit().completeOnTimeout(p, 5, TimeUnit.SECONDS).join().isAlive());
    assertThat(alive).isNotEqualTo(Optional.of(true));
  }

  @Test
  void aSpentDeadlineFailsWithoutStartingTheCli() throws IOException {
    final Throwable failure =
        catchThrowable(
            () -> h.generate(h.settings("ok"), h.request("", "x", "Out.json", Duration.ZERO)));

    assertThat(failure).hasMessage("claude-code call timed out after PT0S");
    assertThat(h.record.resolve("args.txt")).doesNotExist();
  }

  @Test
  void closeStopsARunningCli() throws Exception {
    try (AgentAdapter adapter = h.factory().create(h.settings("hang"), h.credentials())) {
      // Checked before the call starts: once it runs, the working copy may already exist.
      assertThat(((ClaudeCodeAgentAdapter) adapter).released()).isTrue();
      final CompletableFuture<Throwable> call =
          CompletableFuture.supplyAsync(() ->
              catchThrowable(
                  () -> adapter.generate(h.request("", "x", "Out.json", Duration.ofSeconds(60)))));
      h.awaitRecord();
      assertThat(((ClaudeCodeAgentAdapter) adapter).released()).isFalse();

      ((ClaudeCodeAgentAdapter) adapter).close();

      assertThat(call.get(10, TimeUnit.SECONDS)).isInstanceOf(AgentException.class);
      assertThat(((ClaudeCodeAgentAdapter) adapter).released()).isTrue();
      assertThatThrownBy(() -> adapter.generate(h.request("Out.json")))
          .isInstanceOf(IllegalStateException.class);
    }
  }

  // Interrupts the thread that runs generate.
  @SuppressWarnings("PMD.DoNotUseThreads")
  @Test
  void anInterruptStopsTheCliAndKeepsTheFlag() throws Exception {
    try (AgentAdapter adapter = h.factory().create(h.settings("hang"), h.credentials())) {
      final CompletableFuture<Thread> thread = new CompletableFuture<>();
      final CompletableFuture<String> outcome =
          CompletableFuture.supplyAsync(() -> {
            thread.complete(Thread.currentThread());
            final Throwable failure =
                catchThrowable(
                    () -> adapter.generate(h.request("", "x", "Out.json", Duration.ofSeconds(60))));
            return failure.getMessage() + " / " + Thread.interrupted();
          });
      h.awaitRecord();

      thread.get().interrupt();

      assertThat(outcome.get(10, TimeUnit.SECONDS))
          .isEqualTo("claude-code call interrupted / true");
    }
  }

  @Test
  void aCopyThatCannotBeDeletedIsReportedAsNotReleased() throws Exception {
    assumeThat(FakeCli.WINDOWS).as("POSIX permissions").isFalse();
    try (AgentAdapter adapter = h.factory().create(h.settings("locked"), h.credentials())) {
      adapter.generate(h.request("Out.json"));

      assertThat(((ClaudeCodeAgentAdapter) adapter).released()).isFalse();
      final Path locked = Path.of(h.recorded("cwd.txt")).resolve("locked");
      Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("rwx------"));
      deleteTree(locked.getParent().getParent());
      assertThat(((ClaudeCodeAgentAdapter) adapter).released()).isTrue();
    }
  }

  private static void deleteTree(final Path root) throws IOException {
    try (Stream<Path> files = Files.walk(root)) {
      for (final Path file : files.sorted(Comparator.reverseOrder()).toList()) {
        Files.delete(file);
      }
    }
  }
}
