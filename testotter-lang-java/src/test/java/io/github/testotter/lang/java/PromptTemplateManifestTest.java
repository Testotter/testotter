package io.github.testotter.lang.java;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The text of a released prompt template ID never changes (LLD O5, §10.3): every template resource
 * is in the checksum manifest {@code prompt-templates.sha256} with the hash of its text, unless it
 * is not released yet. Editing a released text fails this test; ship the change as {@code
 * <name>@<n+1>} and add that ID to the manifest.
 */
class PromptTemplateManifestTest {

  /** Template IDs whose text is still a placeholder: never part of a release. */
  private static final Set<String> NOT_RELEASED_YET = Set.of("junit-integration@1");

  private static Map<String, String> manifest() throws IOException {
    final Map<String, String> entries = new TreeMap<>();
    try (InputStream in =
        PromptTemplateManifestTest.class.getResourceAsStream("/prompt-templates.sha256")) {
      for (final String line :
          new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
        if (!line.isBlank() && !line.startsWith("#")) {
          final String[] parts = line.strip().split(" +", 2);
          entries.put(parts[0], parts[1]);
        }
      }
    }
    return entries;
  }

  private static Map<String, String> templates() throws IOException, URISyntaxException {
    final Path dir =
        Path.of(JavaLanguageAdapter.class.getResource("prompts/junit-unit@1.md").toURI())
            .getParent();
    final Map<String, String> hashes = new TreeMap<>();
    try (Stream<Path> files = Files.list(dir)) {
      for (final Path file : files.toList()) {
        final String name = file.getFileName().toString();
        hashes.put(
            name.substring(0, name.length() - ".md".length()),
            JavaLanguageAdapter.sha256(Files.readString(file, StandardCharsets.UTF_8)));
      }
    }
    return hashes;
  }

  @Test
  void releasedTemplateTextsMatchTheManifest() throws IOException, URISyntaxException {
    final Map<String, String> manifest = manifest();
    final Map<String, String> templates = templates();

    assertThat(manifest.keySet()).as("manifest IDs with a template").isSubsetOf(templates.keySet());
    manifest.forEach((id, hash) ->
        assertThat(templates.get(id))
            .as("text of released template %s (bump the ID instead of editing it)", id)
            .isEqualTo(hash));
  }

  @Test
  void everyTemplateIsReleasedOrMarkedNotReleasedYet() throws IOException, URISyntaxException {
    final Map<String, String> manifest = manifest();

    assertThat(templates().keySet())
        .as("templates missing from prompt-templates.sha256")
        .allSatisfy(
            id -> assertThat(manifest.containsKey(id) || NOT_RELEASED_YET.contains(id)).isTrue());
    assertThat(NOT_RELEASED_YET)
        .as("not released yet, but in the manifest")
        .doesNotContainAnyElementsOf(manifest.keySet());
  }
}
