package io.github.testotter.core.steering;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.steering.RuleSetDocument;
import io.github.testotter.spi.steering.SteeringLayer;
import io.github.testotter.spi.steering.SteeringSource;
import io.github.testotter.spi.steering.SteeringSourceContext;
import io.github.testotter.tck.SteeringSourceContract;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The built-in directory source (LLD §23.5, T2.2). */
class DirectorySteeringSourceTest extends SteeringSourceContract {

  @TempDir private static Path project;

  @BeforeAll
  static void createFiles() throws IOException {
    final Path dir = Files.createDirectories(project.resolve("testotter/steering/nested"));
    Files.writeString(dir.resolve("../b.md"), "---\nid: b1\n---\nB\n", StandardCharsets.UTF_8);
    Files.writeString(dir.resolve("../a.md"), "---\nid: a1\n---\nA\n", StandardCharsets.UTF_8);
    Files.writeString(dir.resolve("c.md"), "---\nid: c1\n---\nC\n", StandardCharsets.UTF_8);
    Files.writeString(dir.resolve("../notes.txt"), "not steering", StandardCharsets.UTF_8);
  }

  @Override
  protected SteeringSource extension() {
    return new DirectorySteeringSource(SteeringLayer.REPO, Path.of("testotter/steering"), 3);
  }

  @Override
  protected SteeringSourceContext context() {
    return new SteeringSourceContext(project);
  }

  @Test
  void loadsMarkdownFilesRecursivelyInPathOrder() {
    assertThat(extension().load(context()))
        .extracting(RuleSetDocument::origin)
        .containsExactly(
            "testotter/steering/a.md", "testotter/steering/b.md", "testotter/steering/nested/c.md");
    assertThat(extension().layer()).isEqualTo(SteeringLayer.REPO);
    assertThat(extension().order()).isEqualTo(3);
  }

  @Test
  void aMissingDirectoryYieldsNothing() {
    assertThat(
            new DirectorySteeringSource(SteeringLayer.MODULE, Path.of("absent"), 0).load(context()))
        .isEmpty();
  }

  @Test
  void filesOutsideTheProjectKeepTheirAbsolutePath(@TempDir final Path elsewhere)
      throws IOException {
    Files.writeString(elsewhere.resolve("x.md"), "---\nid: x1\n---\n", StandardCharsets.UTF_8);

    assertThat(new DirectorySteeringSource(SteeringLayer.MODULE, elsewhere, 0).load(context()))
        .extracting(RuleSetDocument::origin)
        .containsExactly(
            elsewhere.toAbsolutePath().normalize().resolve("x.md").toString().replace('\\', '/'));
  }

  @Test
  void unreadableFilesFailWithACode(@TempDir final Path dir) throws IOException {
    assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
    final Path file = Files.writeString(dir.resolve("x.md"), "---\nid: x1\n---\n");
    Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("---------"));
    assumeFalse(Files.isReadable(file), "running as a user that can read any file");

    final TestotterException e =
        catchThrowableOfType(
            TestotterException.class,
            () ->
                new DirectorySteeringSource(SteeringLayer.MODULE, dir, 0)
                    .load(new SteeringSourceContext(dir)));

    assertThat(e.code()).isEqualTo("TOE-202");
    assertThat(e)
        .hasMessageStartingWith("cannot read steering source ")
        .hasMessageContaining("x.md");
  }

  @Test
  void unreadableDirectoriesFailWithACode(@TempDir final Path dir) throws IOException {
    assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
    final Path locked = Files.createDirectories(dir.resolve("locked"));

    final TestotterException e = loadLocked(dir, locked);

    assertThat(e.code()).isEqualTo("TOE-202");
  }

  /** Loads with {@code locked} unreadable, then makes it readable again for the cleanup. */
  private static TestotterException loadLocked(final Path dir, final Path locked)
      throws IOException {
    Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("---------"));
    try {
      assumeFalse(Files.isReadable(locked), "running as a user that can read any directory");
      return catchThrowableOfType(
          TestotterException.class,
          () ->
              new DirectorySteeringSource(SteeringLayer.MODULE, dir, 0)
                  .load(new SteeringSourceContext(dir)));
    } finally {
      Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("rwx------"));
    }
  }
}
