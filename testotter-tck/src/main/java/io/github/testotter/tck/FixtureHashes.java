package io.github.testotter.tck;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

/** Hash snapshots and edits of a {@link LanguageAdapterContract} fixture project. */
final class FixtureHashes {

  /** Key prefix of a {@code fixtureHash}; the key ends with the relative file. */
  static final String FIXTURE = "fixture:";

  private FixtureHashes() {}

  /** Every {@code testHash} by {@code test:<id>} and every managed {@code fixtureHash}. */
  static Map<String, String> of(final LanguageAdapter adapter, final ProjectLayout layout) {
    final Map<String, String> hashes = new TreeMap<>();
    for (final DiscoveredTest test : adapter.discoverTests(layout).tests()) {
      hashes.put("test:" + test.id(), adapter.testHash(test));
      if (test.managed()) {
        hashes.put(
            FIXTURE + layout.projectDir().relativize(test.file()).toString().replace('\\', '/'),
            adapter.fixtureHash(test.file()));
      }
    }
    return hashes;
  }

  /** Applies an edit whose target occurs exactly once. */
  static void apply(final Path project, final SourceEdit edit) throws IOException {
    final Path file = project.resolve(edit.file());
    final String text = Files.readString(file, StandardCharsets.UTF_8);
    final int at = text.indexOf(edit.target());

    assertThat(at).as("%s contains %s", edit.file(), edit.target()).isNotNegative();
    assertThat(text.indexOf(edit.target(), at + 1))
        .as("%s contains %s only once", edit.file(), edit.target())
        .isNegative();
    Files.writeString(
        file,
        text.substring(0, at) + edit.replacement() + text.substring(at + edit.target().length()),
        StandardCharsets.UTF_8);
  }
}
