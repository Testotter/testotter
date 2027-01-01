package io.github.testotter.generate.prompt;

import io.github.testotter.core.spec.Steps;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.ExampleTable;
import io.github.testotter.model.Step;
import io.github.testotter.model.StepKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** The clauses to implement as prompt text, every step with its index (LLD §10.3). */
final class ClauseText {

  private ClauseText() {}

  /**
   * The indexes of the {@code Then} steps of a clause, {@code And}/{@code But} after it included.
   */
  static List<Integer> thenSteps(final Clause clause) {
    final List<StepKind> kinds = Steps.effectiveKinds(clause.steps());
    final List<Integer> indexes = new ArrayList<>();
    for (int i = 0; i < kinds.size(); i++) {
      if (kinds.get(i) == StepKind.THEN) {
        indexes.add(i);
      }
    }
    return List.copyOf(indexes);
  }

  /** The clauses, separated by a blank line, each with its method name if it has one. */
  static String of(final List<Clause> clauses, final Map<ClauseId, String> methodNames) {
    final List<String> parts = new ArrayList<>();
    clauses.forEach(
        clause -> parts.add(clause(clause, Optional.ofNullable(methodNames.get(clause.id())))));
    return String.join("\n", parts);
  }

  private static String clause(final Clause clause, final Optional<String> method) {
    final StringBuilder text = new StringBuilder(256);
    text.append("## ")
        .append(clause.id().value())
        .append(' ')
        .append(clause.title())
        .append("\n\n");
    final List<Step> steps = clause.steps();
    for (int i = 0; i < steps.size(); i++) {
      text.append("- [").append(i).append("] ").append(step(steps.get(i))).append('\n');
    }
    clause.table().ifPresent(table -> table(text, table));
    if (!clause.implNotes().isEmpty()) {
      text.append("\nImplementation notes:\n\n");
      clause.implNotes().forEach(note -> text.append("- ").append(note).append('\n'));
    }
    final List<Integer> then = thenSteps(clause);
    text.append("\nSteps to assert (`assertedThenSteps`): ")
        .append(
            then.isEmpty()
                ? "none"
                : String.join(", ", then.stream().map(String::valueOf).toList()))
        .append('\n');
    method.ifPresent(name -> text.append("Test method: `").append(name).append("`\n"));
    return text.toString();
  }

  private static String step(final Step step) {
    if (step.kind() == StepKind.PROSE) {
      return step.text();
    }
    final String name = step.kind().name();
    return name.charAt(0) + name.substring(1).toLowerCase(Locale.ROOT) + " " + step.text();
  }

  private static void table(final StringBuilder text, final ExampleTable table) {
    text.append("\nExamples:\n\n");
    row(text, table.header());
    text.append('|');
    table.header().forEach(cell -> text.append(" --- |"));
    text.append('\n');
    table.rows().forEach(row -> row(text, row));
  }

  private static void row(final StringBuilder text, final List<String> cells) {
    text.append('|');
    cells.forEach(cell -> text.append(' ').append(cell.replace("|", "\\|")).append(" |"));
    text.append('\n');
  }
}
