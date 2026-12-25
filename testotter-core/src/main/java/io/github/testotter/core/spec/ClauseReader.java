package io.github.testotter.core.spec;

import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.ExampleTable;
import io.github.testotter.model.LineRole;
import io.github.testotter.model.SourceRange;
import io.github.testotter.model.Step;
import io.github.testotter.model.StepKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads the lines of one clause into a {@link Clause} (LLD §5.3). Not thread-safe. */
final class ClauseReader {

  private static final Pattern LIST_MARKER = Pattern.compile("^\\s*(?:[-*+]|\\d{1,9}[.)])\\s+");
  private static final Pattern STEP =
      Pattern.compile("^(given|when|then|and|but)\\b\\s*(.*)$", Pattern.CASE_INSENSITIVE);
  private static final Pattern IMPL_NOTE = Pattern.compile("^\\s*>\\s*impl:\\s*(.*)$");
  private static final Pattern QUOTE_PREFIX = Pattern.compile("^\\s*(?:>\\s*)+");

  private final List<String> lines;
  private final BlockMap blocks;
  private final Markers markers;
  private final List<Step> steps = new ArrayList<>();
  private final List<String> implNotes = new ArrayList<>();
  private final Map<Integer, LineRole> lineRoles = new TreeMap<>();

  ClauseReader(final List<String> lines, final BlockMap blocks, final List<MarkerError> errors) {
    this.lines = lines;
    this.blocks = blocks;
    this.markers = new Markers(errors);
  }

  /**
   * Reads a clause.
   *
   * @param id the clause ID
   * @param title the clause title
   * @param headingLine 1-based line of the clause heading
   * @param lastLine 1-based last line before the next boundary heading or EOF
   */
  Clause read(final ClauseId id, final String title, final int headingLine, final int lastLine) {
    lineRoles.put(headingLine, LineRole.HEADING);
    int endLine = headingLine;
    for (int line = headingLine + 1; line <= lastLine; line++) {
      final LineKind kind = blocks.kind(line);
      if (kind != LineKind.BLANK) {
        endLine = line;
        readLine(line, kind);
      }
    }
    assignStepRoles();
    return new Clause(
        id,
        title,
        steps,
        table(headingLine, endLine),
        implNotes,
        markers.renamedFrom(),
        markers.pending(),
        new SourceRange(headingLine, endLine),
        lineRoles);
  }

  private void readLine(final int line, final LineKind kind) {
    final String raw = lines.get(line - 1);
    if (kind == LineKind.CODE) {
      lineRoles.put(line, LineRole.PROSE);
      return;
    }
    final String text = markers.scan(raw, line);
    if (QUOTE_PREFIX.matcher(text).replaceFirst("").isBlank()) {
      lineRoles.put(line, LineRole.NOTE);
      return;
    }
    switch (kind) {
      case TABLE -> lineRoles.put(line, LineRole.TABLE_ROW);
      case QUOTE -> quote(line, text);
      case TEXT -> step(line, text);
      default -> lineRoles.put(line, LineRole.PROSE);
    }
  }

  private void quote(final int line, final String text) {
    final Matcher note = IMPL_NOTE.matcher(text);
    if (note.matches()) {
      implNotes.add(note.group(1).strip());
      lineRoles.put(line, LineRole.NOTE);
    } else {
      lineRoles.put(line, LineRole.PROSE);
    }
  }

  private void step(final int line, final String text) {
    final String content = LIST_MARKER.matcher(text).replaceFirst("").strip();
    final Matcher keyword = STEP.matcher(content);
    if (keyword.matches()) {
      final StepKind kind = StepKind.valueOf(keyword.group(1).toUpperCase(Locale.ROOT));
      steps.add(new Step(kind, keyword.group(2).strip(), line));
    } else {
      steps.add(new Step(StepKind.PROSE, content, line));
    }
  }

  /** Step lines get their effective role: {@code And} after {@code Then} is a {@code THEN} line. */
  private void assignStepRoles() {
    final List<StepKind> effective = Steps.effectiveKinds(steps);
    for (int i = 0; i < steps.size(); i++) {
      lineRoles.put(steps.get(i).line(), role(effective.get(i)));
    }
  }

  private static LineRole role(final StepKind kind) {
    return switch (kind) {
      case GIVEN -> LineRole.GIVEN;
      case WHEN -> LineRole.WHEN;
      case THEN -> LineRole.THEN;
      case AND, BUT -> LineRole.AND;
      case PROSE -> LineRole.PROSE;
    };
  }

  private Optional<ExampleTable> table(final int headingLine, final int endLine) {
    return blocks.firstTable(headingLine, endLine).map(TableCells::read);
  }
}
