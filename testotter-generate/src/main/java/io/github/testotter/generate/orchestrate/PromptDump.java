package io.github.testotter.generate.orchestrate;

import io.github.testotter.generate.GenerateErrors;
import io.github.testotter.generate.prompt.RenderedPrompt;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Writes the prompts and responses of a run with {@code --debug-prompts} (LLD §10.7): {@code
 * build/testotter/generate/prompts/<spec path>/<attempt>.system.md}, {@code .user.md} and {@code
 * .response.txt}, as sent and received, after the context policies.
 */
final class PromptDump {

  private final boolean enabled;
  private final Path dir;

  PromptDump(final boolean enabled, final Path outputDir) {
    this.enabled = enabled;
    this.dir = outputDir.resolve("generate/prompts");
  }

  void prompt(final String specPath, final int attempt, final RenderedPrompt prompt) {
    write(specPath, attempt + ".system.md", prompt.systemPrompt());
    write(specPath, attempt + ".user.md", prompt.userPrompt());
  }

  void response(final String specPath, final int attempt, final String response) {
    write(specPath, attempt + ".response.txt", response);
  }

  private void write(final String specPath, final String name, final String text) {
    if (!enabled) {
      return;
    }
    final Path file = dir.resolve(specPath).resolve(name);
    try {
      Files.createDirectories(file.getParent());
      Files.writeString(file, text, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw GenerateErrors.unwritable(file.toString().replace('\\', '/'), e);
    }
  }
}
