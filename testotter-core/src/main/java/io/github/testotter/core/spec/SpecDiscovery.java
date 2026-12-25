package io.github.testotter.core.spec;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.stream.Stream;

/** Finds the spec files of a project (LLD §5.1). */
public final class SpecDiscovery {

  /** The default glob: every Markdown file under {@code specs/}. */
  public static final List<String> DEFAULT_GLOBS = List.of("specs/**/*.md");

  private SpecDiscovery() {}

  /**
   * Finds the spec files matching any of the globs. Files whose front matter lacks the {@code
   * testotter} key are ignored.
   *
   * @param root the directory that spec paths are relative to (the project root)
   * @param globs repo-relative globs with {@code /} separators, e.g. {@code specs/**}{@code /*.md}
   * @return the spec files, sorted by path
   * @throws IOException if a directory or file cannot be read
   * @throws IllegalArgumentException if a glob is absolute or contains {@code .}, {@code ..},
   *     {@code \} or empty segments
   */
  public static List<SpecFile> find(final Path root, final List<String> globs) throws IOException {
    final List<Glob> compiled = globs.stream().map(Glob::compile).toList();
    final Map<String, Path> candidates = new TreeMap<>();
    for (final Glob glob : compiled) {
      collect(root, glob, candidates);
    }
    final List<SpecFile> specs = new ArrayList<>();
    for (final Map.Entry<String, Path> candidate : candidates.entrySet()) {
      final Path file = candidate.getValue();
      final String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
      FrontMatterParser.parse(text)
          .ifPresent(result -> specs.add(new SpecFile(candidate.getKey(), file, text, result)));
    }
    return List.copyOf(specs);
  }

  /**
   * Returns the path of a file relative to the root, with {@code /} separators on every OS.
   *
   * @param root the project root
   * @param file a file below the root
   * @return the repo-relative path
   */
  static String repoPath(final Path root, final Path file) {
    final StringJoiner path = new StringJoiner("/");
    for (final Path name : root.relativize(file)) {
      path.add(name.toString());
    }
    return path.toString();
  }

  private static void collect(final Path root, final Glob glob, final Map<String, Path> candidates)
      throws IOException {
    final Path base = glob.base().isEmpty() ? root : root.resolve(glob.base());
    if (!Files.isDirectory(base)) {
      return;
    }
    try (Stream<Path> files = Files.walk(base)) {
      files
          .filter(Files::isRegularFile)
          .forEach(file -> {
            final String path = repoPath(root, file);
            if (glob.matches(path)) {
              candidates.put(path, file);
            }
          });
    }
  }
}
