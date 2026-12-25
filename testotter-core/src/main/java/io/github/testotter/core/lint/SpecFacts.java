package io.github.testotter.core.lint;

import io.github.testotter.core.spec.FrontMatter;
import io.github.testotter.core.spec.FrontMatterError;
import io.github.testotter.core.spec.FrontMatterResult;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.core.spec.SpecSyntax;
import io.github.testotter.model.Clause;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/** Shared lookups into a parsed spec. */
final class SpecFacts {

  private static final Pattern LINE_BREAK = Pattern.compile("\\R");

  private SpecFacts() {}

  static Optional<FrontMatter> frontMatter(final ParsedSpec spec) {
    return spec.frontMatter() instanceof FrontMatterResult.Parsed parsed
        ? Optional.of(parsed.frontMatter())
        : Optional.empty();
  }

  static List<FrontMatterError> frontMatterErrors(final ParsedSpec spec) {
    return spec.frontMatter() instanceof FrontMatterResult.Invalid invalid
        ? invalid.errors()
        : List.of();
  }

  static int keyLine(final FrontMatter frontMatter, final String key) {
    return frontMatter.keyLines().getOrDefault(key, 1);
  }

  static boolean isPendingKey(final String key) {
    return "pending".equals(key) || key.startsWith("pending.");
  }

  /** Returns the line of the first marker with this name in the clause, else the heading line. */
  static int markerLine(final ParsedSpec spec, final Clause clause, final String marker) {
    final String[] lines = LINE_BREAK.split(spec.file().text(), -1);
    return IntStream.rangeClosed(clause.range().startLine(), clause.range().endLine())
        .filter(line -> hasMarker(lines[line - 1], marker))
        .findFirst()
        .orElse(clause.range().startLine());
  }

  private static boolean hasMarker(final String line, final String marker) {
    return SpecSyntax.MARKER.matcher(line).results().anyMatch(m -> marker.equals(m.group(1)));
  }
}
