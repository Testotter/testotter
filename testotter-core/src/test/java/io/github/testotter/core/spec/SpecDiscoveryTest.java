package io.github.testotter.core.spec;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SpecDiscoveryTest {

  private static final String UNIT_SPEC = "---\ntestotter: 1\nlevel: unit\nsubject: A\n---\n";

  @TempDir private Path root;

  private void write(final String path, final String text) throws IOException {
    final Path file = root.resolve(path);
    Files.createDirectories(file.getParent());
    Files.writeString(file, text, StandardCharsets.UTF_8);
  }

  @Test
  void findsSpecsSortedByRepoRelativePath() throws IOException {
    write("specs/refund.md", UNIT_SPEC);
    write("specs/payment/capture.md", UNIT_SPEC);
    write("specs/payment/broken.md", "---\ntestotter: 1\n---\n");
    write("specs/README.md", "# Specs\n");
    write("specs/notes.md", "---\ntitle: Notes\n---\n");
    write("specs/refund.txt", UNIT_SPEC);
    write("docs/refund.md", UNIT_SPEC);

    final List<SpecFile> specs = SpecDiscovery.find(root, SpecDiscovery.DEFAULT_GLOBS);

    assertThat(specs)
        .extracting(SpecFile::path)
        .containsExactly("specs/payment/broken.md", "specs/payment/capture.md", "specs/refund.md");
    assertThat(specs.get(0).frontMatter()).isInstanceOf(FrontMatterResult.Invalid.class);
    assertThat(specs.get(2).frontMatter()).isInstanceOf(FrontMatterResult.Parsed.class);
    assertThat(specs.get(2).file()).isEqualTo(root.resolve("specs/refund.md"));
    assertThat(specs.get(2).text()).isEqualTo(UNIT_SPEC);
  }

  @Test
  void overlappingGlobsYieldEachSpecOnce() throws IOException {
    write("specs/refund.md", UNIT_SPEC);
    write("modules/billing/specs/invoice.md", UNIT_SPEC);

    assertThat(SpecDiscovery.find(root, List.of("specs/**/*.md", "**/*.md", "specs/refund.md")))
        .extracting(SpecFile::path)
        .containsExactly("modules/billing/specs/invoice.md", "specs/refund.md");
  }

  @Test
  void missingSpecDirectoryYieldsNothing() throws IOException {
    write("specs", "not a directory");

    assertThat(SpecDiscovery.find(root, SpecDiscovery.DEFAULT_GLOBS)).isEmpty();
    assertThat(SpecDiscovery.find(root, List.of("missing/**/*.md"))).isEmpty();
    assertThat(SpecDiscovery.find(root, List.of())).isEmpty();
  }

  @Test
  void invalidUtf8IsReplacedNotFatal() throws IOException {
    final Path file = root.resolve("specs/latin1.md");
    Files.createDirectories(file.getParent());
    Files.write(file, (UNIT_SPEC + "Caf\u00e9\n").getBytes(StandardCharsets.ISO_8859_1));

    assertThat(SpecDiscovery.find(root, SpecDiscovery.DEFAULT_GLOBS))
        .singleElement()
        .satisfies(spec -> assertThat(spec.text()).endsWith("Caf\uFFFD\n"));
  }

  @Test
  void repoPathsUseSlashOnEveryOperatingSystem() {
    final Path file = root.resolve("specs").resolve("payment").resolve("refund.md");

    assertThat(SpecDiscovery.repoPath(root, file))
        .isEqualTo("specs/payment/refund.md")
        .doesNotContain("\\");
  }
}
