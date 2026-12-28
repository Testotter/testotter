package io.github.testotter.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.TestotterException;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The generation class path {@code lib/generate/} (plan T9.8, LLD §25.3). */
class GenerationClassPathTest {

  @TempDir Path tempDir;

  @Test
  void theBuildPointsTheTestsAtTheGenerationClassPath() {
    assertThat(GenerationClassPath.directory())
        .isEqualTo(Path.of(System.getProperty(GenerationClassPath.DIRECTORY_PROPERTY)));
  }

  @Test
  void withoutTheOverrideTheDirectoryIsNextToTheCliClasses() throws Exception {
    final Path classes =
        Path.of(
            GenerationClassPath.class.getProtectionDomain().getCodeSource().getLocation().toURI());

    assertThat(GenerationClassPath.directory(Optional.empty()))
        .isEqualTo(classes.resolveSibling("generate"));
  }

  @Test
  void aMissingDirectoryMeansGenerationIsUnavailable() {
    final Path missing = tempDir.resolve("generate");

    assertThatThrownBy(() -> GenerationClassPath.open(missing))
        .isInstanceOfSatisfying(
            TestotterException.class,
            e -> {
              assertThat(e.code()).isEqualTo("TOE-905");
              assertThat(e.getMessage())
                  .isEqualTo(
                      "generation is not available: the generation class path "
                          + CliPaths.slashes(missing)
                          + " does not exist");
            });
  }

  @Test
  void aDirectoryWithoutTheServiceMeansGenerationIsUnavailable() throws Exception {
    final Path empty = Files.createDirectories(tempDir.resolve("generate"));

    try (URLClassLoader loader = GenerationClassPath.open(empty)) {
      assertThat(loader.getURLs()).isEmpty();
      assertThatThrownBy(() -> GenerationClassPath.service(loader, empty))
          .isInstanceOfSatisfying(
              TestotterException.class,
              e ->
                  assertThat(e.getMessage())
                      .endsWith("no generation service in " + CliPaths.slashes(empty)));
    }
  }
}
