package io.github.testotter.lang.java;

import io.github.testotter.model.Level;
import io.github.testotter.spi.lang.PromptTemplate;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** The prompt templates of the Java adapter, one resource per level (LLD §10.3). */
final class PromptTemplates {

  private PromptTemplates() {}

  static PromptTemplate load(final Level level) {
    final String id = "junit-" + level.name().toLowerCase(Locale.ROOT) + "@1";
    try (InputStream in = JavaLanguageAdapter.class.getResourceAsStream("prompts/" + id + ".md")) {
      return new PromptTemplate(id, new String(in.readAllBytes(), StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
