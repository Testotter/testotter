package io.github.testotter.core.lock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import io.github.testotter.model.TestotterException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Lock file paths, format and round trip (LLD §11.1, T2.3). */
class LockStoreTest {

  @TempDir private Path project;

  @Test
  void mapsSpecPathsToLockPaths() {
    assertThat(LockStore.lockPath("specs/a/b.md"))
        .isEqualTo("testotter/locks/specs/a/b.md.lock.json");
  }

  @Test
  void writesTheCommittedFormat() throws IOException {
    new LockStore(project).write(LockFixture.lock());

    assertThat(
            Files.readString(
                project.resolve("testotter/locks/specs/payment/refund.md.lock.json"),
                StandardCharsets.UTF_8))
        .isEqualTo(LockFixture.golden());
  }

  @Test
  void writeThenReadRoundTrips() {
    final LockStore store = new LockStore(project);
    store.write(LockFixture.lock());

    assertThat(store.read(LockFixture.SPEC)).contains(LockFixture.lock());
  }

  @Test
  void repeatedWritesAreByteIdentical() throws IOException {
    final LockStore store = new LockStore(project);
    final Path file = project.resolve(LockStore.lockPath(LockFixture.SPEC));
    store.write(LockFixture.lock());
    final byte[] first = Files.readAllBytes(file);

    store.write(store.read(LockFixture.SPEC).orElseThrow());

    assertThat(Files.readAllBytes(file)).isEqualTo(first);
  }

  @Test
  void aSpecWithoutLockHasNone() {
    assertThat(new LockStore(project).read("specs/none.md")).isEmpty();
  }

  @Test
  void unreadableOrUnwritableFilesFailWithACode() throws IOException {
    final LockStore store = new LockStore(project);
    Files.createDirectories(project.resolve(LockStore.lockPath("specs/dir.md")));
    Files.createDirectories(project.resolve("testotter/locks"));
    Files.writeString(project.resolve("testotter/locks/specs-file"), "x");

    assertThat(
            catchThrowableOfType(TestotterException.class, () -> store.read("specs/dir.md")).code())
        .isEqualTo("TOE-103");
    assertThat(
            catchThrowableOfType(
                    TestotterException.class,
                    () ->
                        store.write(
                            LockFile.of("specs-file/a.md", "C", "sha256:f", java.util.Map.of())))
                .code())
        .isEqualTo("TOE-103");
  }

  @Test
  void deleteRemovesTheLockFileIfItExists() throws IOException {
    final LockStore store = new LockStore(project);
    store.write(LockFixture.lock());

    store.delete(LockFixture.SPEC);
    store.delete(LockFixture.SPEC);

    assertThat(store.read(LockFixture.SPEC)).isEmpty();
    Files.createDirectories(project.resolve(LockStore.lockPath("specs/full.md")).resolve("x"));
    assertThat(
            catchThrowableOfType(TestotterException.class, () -> store.delete("specs/full.md"))
                .code())
        .isEqualTo("TOE-103");
  }
}
