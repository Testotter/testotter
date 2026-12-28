package io.github.testotter.agent.claudecode;

import io.github.testotter.spi.agent.AgentException;
import java.io.IOException;
import java.lang.System.Logger.Level;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;

/**
 * The temporary directories of one call (LLD §14.1): {@code work}, a copy of the request's {@code
 * workDir} in which the CLI runs, and {@code meta} beside it, which holds the system prompt, the
 * standard streams and the MCP configuration and is not visible to the agent's file tools.
 */
final class WorkingCopy implements AutoCloseable {

  /** The largest output file the adapter reads back. */
  static final long MAX_OUTPUT_BYTES = 1024L * 1024L;

  private static final System.Logger LOG = System.getLogger(WorkingCopy.class.getName());

  private final Path root;
  private final Path work;
  private final Path meta;

  private WorkingCopy(final Path root) {
    this.root = root;
    this.work = root.resolve("work");
    this.meta = root.resolve("meta");
  }

  /**
   * Creates the directories under the temporary directory and copies {@code workDir} into {@code
   * work}: directories and regular files only; symbolic links and the output file are left out, so
   * the CLI never follows a link out of the copy and a stale output file is never read back.
   *
   * @param workDir the request's working directory
   * @param output the output file, relative to {@code workDir}
   * @return the working copy
   * @throws AgentException if the copy fails
   */
  static WorkingCopy create(final Path workDir, final Path output) throws AgentException {
    final WorkingCopy copy;
    try {
      copy =
          new WorkingCopy(
              Files.createTempDirectory(
                  "testotter-claude-code-",
                  ownerOnly(FileSystems.getDefault().supportedFileAttributeViews())));
    } catch (final IOException e) {
      throw new AgentException("cannot create the claude-code working copy: " + e.getMessage(), e);
    }
    try {
      Files.createDirectories(copy.work);
      Files.createDirectories(copy.meta);
      if (Files.isDirectory(workDir, LinkOption.NOFOLLOW_LINKS)) {
        copy.copyFrom(workDir, output);
      }
      return copy;
    } catch (final IOException e) {
      copy.close();
      throw new AgentException(
          "cannot copy " + workDir + " to the claude-code working copy: " + e.getMessage(), e);
    }
  }

  /**
   * Returns the attributes that make a new directory accessible to its owner only: {@code
   * rwx------} where POSIX permissions exist; none elsewhere (on Windows the temporary directory is
   * already per user).
   *
   * @param views the file attribute views of the file system
   * @return the attributes
   */
  static FileAttribute<?>[] ownerOnly(final Set<String> views) {
    return views.contains("posix")
        ? new FileAttribute<?>[] {
          PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------"))
        }
        : new FileAttribute<?>[0];
  }

  private void copyFrom(final Path workDir, final Path output) throws IOException {
    Files.walkFileTree(
        workDir,
        new SimpleFileVisitor<>() {
          @Override
          public FileVisitResult preVisitDirectory(final Path dir, final BasicFileAttributes attrs)
              throws IOException {
            final Path relative = workDir.relativize(dir);
            if (relative.equals(output)) {
              LOG.log(Level.DEBUG, "claude-code working copy leaves out {0}", relative);
              return FileVisitResult.SKIP_SUBTREE;
            }
            Files.createDirectories(work.resolve(relative.toString()));
            return FileVisitResult.CONTINUE;
          }

          @Override
          public FileVisitResult visitFile(final Path file, final BasicFileAttributes attrs)
              throws IOException {
            final Path relative = workDir.relativize(file);
            if (attrs.isRegularFile() && !relative.equals(output)) {
              Files.copy(file, work.resolve(relative.toString()));
            } else {
              LOG.log(Level.DEBUG, "claude-code working copy leaves out {0}", relative);
            }
            return FileVisitResult.CONTINUE;
          }
        });
  }

  /**
   * Returns the directory in which the CLI runs.
   *
   * @return the {@code work} directory
   */
  Path work() {
    return work;
  }

  /**
   * Returns a file of the {@code meta} directory.
   *
   * @param name the file name
   * @return the file
   */
  Path meta(final String name) {
    return meta.resolve(name);
  }

  /**
   * Reads a file of the {@code meta} directory as UTF-8 text, malformed bytes replaced.
   *
   * @param name the file name
   * @return the text, or the empty string if the file cannot be read
   */
  String metaText(final String name) {
    try {
      return new String(Files.readAllBytes(meta(name)), StandardCharsets.UTF_8);
    } catch (final IOException e) {
      return "";
    }
  }

  /**
   * Returns the root directory of the copy.
   *
   * @return the root
   */
  Path root() {
    return root;
  }

  /**
   * Reads the output file the agent wrote: it must be a regular file (not a link) of at most 1 MiB
   * in valid UTF-8.
   *
   * @param output the output file, relative to {@code work}
   * @return the bytes of the file
   * @throws AgentException if the file is missing or not acceptable
   */
  byte[] readOutput(final Path output) throws AgentException {
    final String name = output.toString().replace('\\', '/');
    final Path file = work.resolve(output.toString());
    final BasicFileAttributes attrs;
    try {
      attrs = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
    } catch (final IOException e) {
      throw new AgentException("the claude-code agent did not write " + name, e);
    }
    if (!attrs.isRegularFile()) {
      throw new AgentException(
          "the claude-code agent wrote " + name + ", not as a regular file", null);
    }
    if (attrs.size() > MAX_OUTPUT_BYTES) {
      throw new AgentException(
          "the claude-code agent wrote " + name + " with more than 1 MiB", null);
    }
    final byte[] bytes;
    try {
      bytes = Files.readAllBytes(file);
      StandardCharsets.UTF_8
          .newDecoder()
          .onMalformedInput(CodingErrorAction.REPORT)
          .onUnmappableCharacter(CodingErrorAction.REPORT)
          .decode(ByteBuffer.wrap(bytes));
    } catch (final CharacterCodingException e) {
      throw new AgentException("the claude-code agent wrote " + name + " not in UTF-8", e);
    } catch (final IOException e) {
      throw new AgentException("cannot read " + name + ": " + e.getMessage(), e);
    }
    return bytes;
  }

  /** Deletes the directories; a file that cannot be deleted is logged and left. */
  @Override
  public void close() {
    if (!Files.exists(root, LinkOption.NOFOLLOW_LINKS)) {
      return;
    }
    try {
      Files.walkFileTree(
          root,
          new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(final Path file, final BasicFileAttributes attrs) {
              delete(file);
              return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(final Path file, final IOException e) {
              delete(file);
              return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(final Path dir, final IOException e) {
              delete(dir);
              return FileVisitResult.CONTINUE;
            }
          });
    } catch (final IOException e) {
      // The visitor handles every failure; walkFileTree declares the exception regardless.
      LOG.log(Level.WARNING, "cannot delete the claude-code working copy {0}: {1}", root, e);
    }
  }

  private static void delete(final Path path) {
    try {
      Files.deleteIfExists(path);
    } catch (final IOException e) {
      LOG.log(Level.WARNING, "cannot delete {0}: {1}", path, e.getMessage());
    }
  }
}
