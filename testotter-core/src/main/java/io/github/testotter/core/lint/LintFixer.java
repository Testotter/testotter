package io.github.testotter.core.lint;

import io.github.testotter.core.spec.ParsedSpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Applies lint fixes in place, preserving every other byte (LLD §6, {@code lint --fix}). */
public final class LintFixer {

  private static final Pattern LINE_BREAK = Pattern.compile("\\R");

  private LintFixer() {}

  /**
   * Applies fixes to a text. Lines keep their own line terminators; a deleted line loses its
   * terminator too.
   *
   * @param text the file content
   * @param fixes fixes for distinct lines of this text
   * @return the fixed content
   * @throws IllegalArgumentException if two fixes target the same line or a line does not exist
   */
  public static String apply(final String text, final List<Fix> fixes) {
    final Map<Integer, Fix> byLine = new TreeMap<>();
    for (final Fix fix : fixes) {
      if (byLine.put(fix.line(), fix) != null) {
        throw new IllegalArgumentException("two fixes for line " + fix.line());
      }
    }
    final StringBuilder out = new StringBuilder(text.length());
    final Matcher lineBreak = LINE_BREAK.matcher(text);
    int start = 0;
    int number = 0;
    boolean more = true;
    while (more) {
      number++;
      final String content;
      final String terminator;
      if (lineBreak.find()) {
        content = text.substring(start, lineBreak.start());
        terminator = lineBreak.group();
        start = lineBreak.end();
      } else {
        content = text.substring(start);
        terminator = "";
        more = false;
      }
      final Fix fix = byLine.remove(number);
      if (fix == null) {
        out.append(content).append(terminator);
      } else {
        fix.replacement().ifPresent(replacement -> out.append(replacement).append(terminator));
      }
    }
    if (!byLine.isEmpty()) {
      throw new IllegalArgumentException("no line " + byLine.keySet().iterator().next());
    }
    return out.toString();
  }

  /**
   * Applies the fixes of the findings to their spec files and writes the changed files.
   *
   * @param specs the specs the findings were reported for
   * @param findings lint findings; those without a fix are ignored
   * @return the repo-relative paths of the changed files, sorted
   * @throws IOException if a file cannot be written
   */
  public static List<String> fix(final SpecSet specs, final List<LintFinding> findings)
      throws IOException {
    final List<String> changed = new ArrayList<>();
    for (final ParsedSpec spec : specs.specs()) {
      final List<Fix> fixes =
          findings.stream()
              .filter(finding -> finding.path().equals(spec.path()))
              .flatMap(finding -> finding.fix().stream())
              .sorted(Comparator.comparingInt(Fix::line))
              .toList();
      if (!fixes.isEmpty()) {
        final String fixed = apply(spec.file().text(), fixes);
        Files.writeString(spec.file().file(), fixed, StandardCharsets.UTF_8);
        changed.add(spec.path());
      }
    }
    return changed;
  }
}
