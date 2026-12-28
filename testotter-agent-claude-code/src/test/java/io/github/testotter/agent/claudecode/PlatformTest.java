package io.github.testotter.agent.claudecode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assumptions.assumeThat;

import io.github.testotter.spi.agent.AgentException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlatformTest {

  private static final Platform WINDOWS = new Platform(true);
  private static final Platform POSIX = new Platform(false);

  @TempDir private Path tmp;

  @Test
  void onWindowsTheCommandIsFoundWithAPathextExtension() throws Exception {
    final Path empty = Files.createDirectories(tmp.resolve("empty"));
    final Path bin = Files.createDirectories(tmp.resolve("bin"));
    final Path cmd = Files.writeString(bin.resolve("claude.cmd"), "@echo off");

    assertThat(WINDOWS.resolve("claude", Map.of("PATH", empty + ";;" + bin)))
        .isEqualTo(cmd.toAbsolutePath());
  }

  @Test
  void onWindowsAnExeComesBeforeACmdByTheDefaultPathext() throws Exception {
    final Path bin = Files.createDirectories(tmp.resolve("bin"));
    Files.writeString(bin.resolve("claude.cmd"), "@echo off");
    final Path exe = Files.writeString(bin.resolve("claude.exe"), "MZ");

    assertThat(WINDOWS.resolve("claude", Map.of("PATH", bin.toString())))
        .isEqualTo(exe.toAbsolutePath());
    assertThat(WINDOWS.resolve("claude", Map.of("PATH", bin.toString(), "PATHEXT", ";.CMD; ")))
        .isEqualTo(bin.resolve("claude.cmd").toAbsolutePath());
  }

  @Test
  void onPosixOnlyAnExecutableFileOnPathIsFound() throws Exception {
    assumeThat(FakeCli.WINDOWS).as("POSIX execute permission").isFalse();
    final Path plain = Files.createDirectories(tmp.resolve("plain"));
    Files.writeString(plain.resolve("claude"), "text");
    final Path bin = Files.createDirectories(tmp.resolve("bin"));
    final Path claude = Files.writeString(bin.resolve("claude"), "#!/bin/sh\n");
    Files.setPosixFilePermissions(claude, PosixFilePermissions.fromString("rwx------"));

    assertThat(POSIX.resolve("claude", Map.of("PATH", plain + ":" + bin)))
        .isEqualTo(claude.toAbsolutePath());
  }

  @Test
  void aCommandWithASeparatorIsAPath() throws IOException, AgentException {
    final Path claude = Files.writeString(tmp.resolve("claude"), "x");

    assertThat(POSIX.resolve(claude.toString(), Map.of())).isEqualTo(claude.toAbsolutePath());
    assertThatThrownBy(() -> POSIX.resolve(tmp.resolve("missing").toString(), Map.of()))
        .isInstanceOf(AgentException.class)
        .hasMessageEndingWith("missing does not exist");
    assertThatThrownBy(() -> WINDOWS.resolve("dir\\claude.exe", Map.of()))
        .hasMessage("the claude-code command dir\\claude.exe does not exist");
  }

  @Test
  void aCommandNotOnPathFails() {
    assertThatThrownBy(() -> POSIX.resolve("claude", Map.of("PATH", tmp.toString())))
        .isInstanceOf(AgentException.class)
        .hasMessage(
            "cannot find the claude-code command claude on PATH; install Claude Code or set"
                + " agent.generate.settings.command");
    assertThatThrownBy(() -> POSIX.resolve("claude", Map.of())).isInstanceOf(AgentException.class);
  }

  @Test
  void onWindowsArgumentsOfABatchFileMustNotContainShellCharacters() {
    final Path cmd = Path.of("claude.CMD");
    final Path bat = Path.of("claude.bat");

    assertThatThrownBy(() -> WINDOWS.checkArguments(cmd, List.of("-p", "C:\\Users\\100%")))
        .isInstanceOf(AgentException.class)
        .hasMessageStartingWith("cannot pass the argument C:\\Users\\100% to claude.CMD");
    assertThatThrownBy(() -> WINDOWS.checkArguments(bat, List.of("a&b")))
        .isInstanceOf(AgentException.class);
    assertThatCode(() -> WINDOWS.checkArguments(cmd, List.of("-p", "plain words")))
        .doesNotThrowAnyException();
    assertThatCode(() -> WINDOWS.checkArguments(Path.of("claude.exe"), List.of("a&b")))
        .doesNotThrowAnyException();
    assertThatCode(() -> POSIX.checkArguments(Path.of("claude.cmd"), List.of("a&b")))
        .doesNotThrowAnyException();
  }

  @Test
  void environmentNamesIgnoreCaseOnlyOnWindows() {
    final Map<String, String> windows = WINDOWS.environmentMap();
    windows.put("Path", "a");
    windows.put("PATH", "b");
    final Map<String, String> posix = POSIX.environmentMap();
    posix.put("Path", "a");
    posix.put("PATH", "b");

    assertThat(windows).hasSize(1).containsEntry("path", "b");
    assertThat(posix).hasSize(2);
  }

  @Test
  void theCurrentPlatformFollowsOsName() {
    assertThat(Platform.current().windows()).isEqualTo(FakeCli.WINDOWS);
  }
}
