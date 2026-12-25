package io.github.testotter.core.spec;

import java.nio.file.Path;
import java.util.Objects;

/**
 * A discovered spec file: a Markdown file whose front matter has the {@code testotter} key.
 *
 * @param path repo-relative path with {@code /} separators, as used in lock files and reports
 * @param file the file on disk
 * @param text the file content
 * @param frontMatter the parsed front matter, valid or with errors
 */
public record SpecFile(String path, Path file, String text, FrontMatterResult frontMatter) {

  /** Rejects missing components. */
  public SpecFile {
    Objects.requireNonNull(path, "path");
    Objects.requireNonNull(file, "file");
    Objects.requireNonNull(text, "text");
    Objects.requireNonNull(frontMatter, "frontMatter");
  }
}
