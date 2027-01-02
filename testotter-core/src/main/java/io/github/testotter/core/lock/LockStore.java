package io.github.testotter.core.lock;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

/**
 * Reads and writes lock files under {@code testotter/locks/} of a project (LLD §11.1): {@code
 * specs/a/b.md} maps to {@code testotter/locks/specs/a/b.md.lock.json}.
 */
public final class LockStore {

  /** Lock directory, relative to the project. */
  public static final String LOCK_DIRECTORY = "testotter/locks/";

  /** Suffix appended to the spec path. */
  public static final String SUFFIX = ".lock.json";

  private final Path projectDir;

  /**
   * Creates a store.
   *
   * @param projectDir the project the spec paths are relative to
   */
  public LockStore(final Path projectDir) {
    this.projectDir = Objects.requireNonNull(projectDir, "projectDir");
  }

  /**
   * Maps a spec path to its lock file path.
   *
   * @param specPath the repo-relative spec path with {@code /} separators
   * @return the repo-relative lock file path with {@code /} separators
   */
  public static String lockPath(final String specPath) {
    return LOCK_DIRECTORY + specPath + SUFFIX;
  }

  /**
   * Reads the lock file of a spec.
   *
   * @param specPath the repo-relative spec path
   * @return the lock file, or empty if the spec has none
   * @throws io.github.testotter.model.TestotterException {@code TOE-101} for another format
   *     version, {@code TOE-102} if the file is malformed, {@code TOE-103} if it cannot be read
   */
  public Optional<LockFile> read(final String specPath) {
    final String relative = lockPath(specPath);
    final String text;
    try {
      text = new String(Files.readAllBytes(projectDir.resolve(relative)), StandardCharsets.UTF_8);
    } catch (NoSuchFileException e) {
      return Optional.empty();
    } catch (IOException e) {
      throw LockErrors.ioFailed(relative, e);
    }
    return Optional.of(LockJson.read(relative, text));
  }

  /**
   * Writes the lock file of its spec, creating directories. Equal lock files give identical bytes.
   *
   * @param lock the lock file
   * @throws io.github.testotter.model.TestotterException {@code TOE-103} if it cannot be written
   */
  public void write(final LockFile lock) {
    final String relative = lockPath(lock.spec());
    final Path file = projectDir.resolve(relative);
    try {
      Files.createDirectories(file.getParent());
      Files.writeString(file, LockJson.write(lock), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw LockErrors.ioFailed(relative, e);
    }
  }

  /**
   * Deletes the lock file of a spec, if it exists.
   *
   * @param specPath the spec path, relative to the project with {@code /}
   * @throws io.github.testotter.model.TestotterException {@code TOE-103} if it cannot be deleted
   */
  public void delete(final String specPath) {
    final String relative = lockPath(specPath);
    try {
      Files.deleteIfExists(projectDir.resolve(relative));
    } catch (IOException e) {
      throw LockErrors.ioFailed(relative, e);
    }
  }
}
