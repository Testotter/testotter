package io.github.testotter.core.hash;

import io.github.testotter.core.spec.SpecSyntax;
import io.github.testotter.model.Clause;
import io.github.testotter.model.LineRole;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Normalizes a clause for {@code clauseHash} (LLD §5.4). */
public final class ClauseNormalizer {

  private static final Pattern LINE_BREAK = Pattern.compile("\\R");
  private static final Pattern KEYWORD =
      Pattern.compile("^(?:given|when|then|and|but)(?![\\w-])", Pattern.CASE_INSENSITIVE);
  private static final Pattern WHITESPACE = Pattern.compile("\\s+");
  private static final Pattern CELL_SEPARATOR = Pattern.compile("(?<!\\\\)\\|");
  private static final Pattern DELIMITER_CELL = Pattern.compile(":?-+:?");
  private static final Set<LineRole> STEP_ROLES =
      EnumSet.of(LineRole.GIVEN, LineRole.WHEN, LineRole.THEN, LineRole.AND);

  private ClauseNormalizer() {}

  /**
   * Returns the normalized text of a clause: its title and every non-blank line, without the clause
   * ID, markers, list markers and extra whitespace; step keywords lower-cased; table rows rebuilt
   * as {@code |a|b|} without the alignment row.
   *
   * @param specText the full text of the spec file the clause was parsed from
   * @param clause the clause
   * @return the normalized lines joined with {@code \n}
   */
  public static String normalize(final String specText, final Clause clause) {
    final List<String> lines = Arrays.asList(LINE_BREAK.split(specText, -1));
    final List<String> normalized = new ArrayList<>();
    normalized.add(collapse(clause.title()));
    final int first = clause.range().startLine() + 1;
    for (int line = first; line <= clause.range().endLine(); line++) {
      final String text = SpecSyntax.MARKER.matcher(lines.get(line - 1)).replaceAll("");
      final LineRole role = clause.lineRoles().get(line);
      if (role == null || text.isBlank()) {
        continue;
      }
      if (role == LineRole.TABLE_ROW) {
        tableRow(text, normalized);
      } else {
        normalized.add(line(text, STEP_ROLES.contains(role)));
      }
    }
    return String.join("\n", normalized);
  }

  /**
   * Returns the {@code clauseHash} of a clause (LLD §8).
   *
   * @param specText the full text of the spec file the clause was parsed from
   * @param clause the clause
   * @return the SHA-256 of the normalized clause
   */
  public static String clauseHash(final String specText, final Clause clause) {
    return Hashes.sha256(normalize(specText, clause));
  }

  private static String line(final String text, final boolean step) {
    final String content = collapse(SpecSyntax.LIST_MARKER.matcher(text).replaceFirst(""));
    return step
        ? KEYWORD.matcher(content).replaceFirst(match -> match.group().toLowerCase(Locale.ROOT))
        : content;
  }

  private static void tableRow(final String text, final List<String> normalized) {
    String row = text.strip();
    if (row.startsWith("|")) {
      row = row.substring(1);
    }
    if (row.endsWith("|") && !row.endsWith("\\|")) {
      row = row.substring(0, row.length() - 1);
    }
    final List<String> cells = new ArrayList<>();
    for (final String cell : CELL_SEPARATOR.split(row, -1)) {
      cells.add(collapse(cell));
    }
    if (cells.stream().allMatch(cell -> DELIMITER_CELL.matcher(cell).matches())) {
      return;
    }
    normalized.add("|" + String.join("|", cells) + "|");
  }

  private static String collapse(final String text) {
    return WHITESPACE.matcher(text.strip()).replaceAll(" ");
  }
}
