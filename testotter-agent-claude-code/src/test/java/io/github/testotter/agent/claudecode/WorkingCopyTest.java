package io.github.testotter.agent.claudecode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assumptions.assumeThat;

import io.github.testotter.spi.agent.AgentException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorkingCopyTest {

  @TempDir private Path tmp;
  private Path locked;
  private Path hidden;

  @Test
  void aMissingWorkDirGivesAnEmptyCopyAndCloseIsIdempotent() throws AgentException {
    try (WorkingCopy copy = WorkingCopy.create(tmp.resolve("missing"), Path.of("Out.json"))) {
      assertThat(copy.work()).isEmptyDirectory();
      assertThat(copy.metaText("stdout.json")).isEmpty();

      closeTwice(copy);

      assertThat(copy.root()).doesNotExist();
    }
  }

  @Test
  void theCopyIsAccessibleToItsOwnerOnlyWherePosixPermissionsExist() {
    assertThat(WorkingCopy.ownerOnly(Set.of("basic", "posix")))
        .singleElement()
        .satisfies(a -> assertThat(a.name()).isEqualTo("posix:permissions"))
        .satisfies(
            a -> assertThat(a.value()).isEqualTo(PosixFilePermissions.fromString("rwx------")));
    assertThat(WorkingCopy.ownerOnly(Set.of("basic", "acl"))).isEmpty();
  }

  @Test
  void anOutputDirectoryIsLeftOutOfTheCopy() throws Exception {
    final Path workDir = Files.createDirectories(tmp.resolve("work/Out.json/inner"));

    try (WorkingCopy copy =
        WorkingCopy.create(workDir.getParent().getParent(), Path.of("Out.json"))) {
      assertThat(copy.work().resolve("Out.json")).doesNotExist();
    }
  }

  @Test
  void anUnreadableFileFailsTheCopyAndLeavesNothing() throws Exception {
    assumeThat(FakeCli.WINDOWS).as("POSIX permissions").isFalse();
    final Path workDir = Files.createDirectories(tmp.resolve("work"));
    final Path secret = Files.writeString(workDir.resolve("secret.txt"), "s");
    Files.setPosixFilePermissions(secret, PosixFilePermissions.fromString("---------"));
    final long before = copies();

    assertThatThrownBy(() -> WorkingCopy.create(workDir, Path.of("Out.json")))
        .isInstanceOf(AgentException.class)
        .hasMessageStartingWith("cannot copy " + workDir + " to the claude-code working copy: ");
    assertThat(copies()).isEqualTo(before);
  }

  @Test
  void closeLeavesWhatItCannotDelete() throws Exception {
    assumeThat(FakeCli.WINDOWS).as("POSIX permissions").isFalse();
    try (WorkingCopy copy = WorkingCopy.create(tmp.resolve("missing"), Path.of("Out.json"))) {
      locked = Files.createDirectories(copy.work().resolve("locked"));
      Files.writeString(locked.resolve("file.txt"), "x");
      Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("r-x------"));
      hidden = Files.createDirectories(copy.work().resolve("hidden"));
      Files.writeString(hidden.resolve("file.txt"), "x");
      Files.setPosixFilePermissions(hidden, PosixFilePermissions.fromString("-wx------"));

      closeTwice(copy);

      assertThat(locked.resolve("file.txt")).exists();
      assertThat(hidden).exists();
      assertThat(copy.meta("x").getParent()).doesNotExist();
      unlock();
    }
    assertThat(locked).doesNotExist();
    assertThat(hidden).doesNotExist();
  }

  @AfterEach
  void unlock() throws IOException {
    for (final Path dir : new Path[] {locked, hidden}) {
      if (dir != null && Files.exists(dir)) {
        Files.setPosixFilePermissions(dir, PosixFilePermissions.fromString("rwx------"));
      }
    }
  }

  private static void closeTwice(final WorkingCopy copy) {
    copy.close();
    copy.close();
  }

  private static long copies() throws IOException {
    try (var files = Files.list(Path.of(System.getProperty("java.io.tmpdir")))) {
      return files
          .filter(p -> p.getFileName().toString().startsWith("testotter-claude-code-"))
          .count();
    }
  }
}
