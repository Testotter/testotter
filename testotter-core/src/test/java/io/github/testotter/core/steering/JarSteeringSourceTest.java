package io.github.testotter.core.steering;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.steering.RuleSetDocument;
import io.github.testotter.spi.steering.SteeringLayer;
import io.github.testotter.spi.steering.SteeringSource;
import io.github.testotter.spi.steering.SteeringSourceContext;
import io.github.testotter.tck.SteeringSourceContract;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The built-in pack source (LLD §7.2, §23.5, T2.2). */
class JarSteeringSourceTest extends SteeringSourceContract {

  @TempDir private static Path project;

  @BeforeAll
  static void createPacks() throws IOException {
    jar(
        project.resolve("assertj.jar"),
        "testotter-steering/",
        "testotter-steering/b.md",
        "testotter-steering/a.md",
        "testotter-steering/nested/x.md",
        "testotter-steering/readme.txt",
        "other/c.md");
    jar(project.resolve("junit.jar"), "testotter-steering/junit.md");
  }

  private static void jar(final Path file, final String... entries) throws IOException {
    try (OutputStream out = Files.newOutputStream(file);
        ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
      for (final String name : entries) {
        zip.putNextEntry(new ZipEntry(name));
        if (!name.endsWith("/")) {
          final String id =
              name.substring(name.lastIndexOf('/') + 1).replace(".md", "").replace(".txt", "");
          zip.write(("---\nid: " + id + "-set\n---\n").getBytes(StandardCharsets.UTF_8));
        }
        zip.closeEntry();
      }
    }
  }

  @Override
  protected SteeringSource extension() {
    return new JarSteeringSource(
        List.of(Path.of("assertj.jar"), project.resolve("junit.jar").toAbsolutePath()), 2);
  }

  @Override
  protected SteeringSourceContext context() {
    return new SteeringSourceContext(project);
  }

  @Test
  void loadsTopLevelMarkdownEntriesJarByJar() {
    assertThat(extension().load(context()))
        .extracting(RuleSetDocument::origin)
        .containsExactly(
            "assertj.jar!/testotter-steering/a.md",
            "assertj.jar!/testotter-steering/b.md",
            "junit.jar!/testotter-steering/junit.md");
    assertThat(extension().layer()).isEqualTo(SteeringLayer.PACK);
    assertThat(extension().order()).isEqualTo(2);
  }

  @Test
  void aMissingJarFailsWithACode() {
    final TestotterException e =
        catchThrowableOfType(
            TestotterException.class,
            () -> new JarSteeringSource(List.of(Path.of("absent.jar")), 0).load(context()));

    assertThat(e.code()).isEqualTo("TOE-202");
    assertThat(e).hasMessageContaining("absent.jar");
  }
}
