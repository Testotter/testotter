package io.github.testotter.agent.claudecode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assumptions.assumeThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProcessesTest {

  @TempDir private Path tmp;

  @Test
  void aProcessThatIgnoresTerminationIsKilledWithItsChildren() throws Exception {
    assumeThat(FakeCli.WINDOWS).as("POSIX signals").isFalse();
    final Path pid = tmp.resolve("child.pid");
    final Path script = tmp.resolve("stubborn");
    Files.writeString(
        script,
        "#!/bin/sh\ntrap '' TERM\nsleep 60 &\necho $! > '" + pid + "'\nwait\nwait\n",
        StandardCharsets.UTF_8);
    Files.setPosixFilePermissions(script, PosixFilePermissions.fromString("rwx------"));
    final Process process = new ProcessBuilder(script.toString()).start();
    final long child = awaitPid(pid);

    Processes.stop(process);

    assertThat(process.isAlive()).isFalse();
    assertThat(
            ProcessHandle.of(child)
                .map(p -> p.onExit().completeOnTimeout(p, 5, TimeUnit.SECONDS).join().isAlive()))
        .isNotEqualTo(java.util.Optional.of(true));
  }

  // Sets the interrupt flag of the test thread before stopping.
  @SuppressWarnings("PMD.DoNotUseThreads")
  @Test
  void anInterruptedStopStillKillsTheProcessAndKeepsTheFlag() throws IOException {
    final Path fake = FakeCli.write(tmp.resolve("hang"), "hang", tmp.resolve("record"), "x");
    final Process process = new ProcessBuilder(fake.toString()).start();

    Thread.currentThread().interrupt();
    Processes.stop(process);
    final boolean interrupted = Thread.interrupted();

    assertThat(interrupted).isTrue();
    assertThat(process.onExit().completeOnTimeout(process, 5, TimeUnit.SECONDS).join().isAlive())
        .isFalse();
  }

  private static long awaitPid(final Path pid) throws IOException, InterruptedException {
    final long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
    while (System.nanoTime() < end) {
      if (Files.exists(pid) && !Files.readString(pid).isBlank()) {
        return Long.parseLong(Files.readString(pid).strip());
      }
      TimeUnit.MILLISECONDS.sleep(20);
    }
    throw new IllegalStateException("no pid in " + pid);
  }
}
