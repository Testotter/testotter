package io.github.testotter.core.spec;

import io.github.testotter.model.Clause;
import io.github.testotter.model.Step;
import io.github.testotter.model.StepKind;
import java.util.List;
import java.util.stream.Collectors;

/** Renders a parsed spec as stable text for golden files. */
final class SpecDump {

  private SpecDump() {}

  static String render(final ParsedSpec spec) {
    final StringBuilder out = new StringBuilder(1024);
    out.append("path: ").append(spec.path()).append('\n');
    spec.clauses().forEach(clause -> clause(out, clause));
    spec.unidentifiedHeadings()
        .forEach(h ->
            out.append("unidentified heading ")
                .append(h.line())
                .append(": ")
                .append(h.text())
                .append('\n'));
    spec.markerErrors()
        .forEach(e ->
            out.append("marker error ")
                .append(e.line())
                .append(' ')
                .append(e.marker())
                .append(": ")
                .append(e.message())
                .append('\n'));
    return out.toString();
  }

  private static void clause(final StringBuilder out, final Clause clause) {
    out.append("clause ")
        .append(clause.id())
        .append(" \"")
        .append(clause.title())
        .append("\" lines ")
        .append(clause.range().startLine())
        .append('-')
        .append(clause.range().endLine())
        .append('\n');
    final List<StepKind> effective = Steps.effectiveKinds(clause.steps());
    for (int i = 0; i < clause.steps().size(); i++) {
      final Step step = clause.steps().get(i);
      final String kind =
          step.kind() == effective.get(i)
              ? step.kind().name()
              : step.kind() + "->" + effective.get(i);
      out.append("  step ")
          .append(i)
          .append(' ')
          .append(kind)
          .append(" line ")
          .append(step.line())
          .append(": ")
          .append(step.text())
          .append('\n');
    }
    clause
        .table()
        .ifPresent(table -> {
          out.append("  table line ")
              .append(table.firstLine())
              .append(": ")
              .append(table.header())
              .append('\n');
          table.rows().forEach(row -> out.append("    ").append(row).append('\n'));
        });
    clause.implNotes().forEach(note -> out.append("  impl: ").append(note).append('\n'));
    clause.renamedFrom().ifPresent(id -> out.append("  renamed-from: ").append(id).append('\n'));
    clause
        .pending()
        .ifPresent(p ->
            out.append("  pending: ")
                .append(p.ticket())
                .append(" until ")
                .append(p.until())
                .append('\n'));
    out.append("  roles: ")
        .append(
            clause.lineRoles().entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining(" ")))
        .append('\n');
  }
}
