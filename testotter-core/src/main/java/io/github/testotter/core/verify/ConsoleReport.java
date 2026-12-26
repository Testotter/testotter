package io.github.testotter.core.verify;

import io.github.testotter.model.Pending;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Formats a {@link VerifyReport} for the console (LLD §12.4, HLD "Verifier"): failing verdicts,
 * then warnings, each grouped by state, every line followed by the fix. Lines end with {@code \n}.
 */
public final class ConsoleReport {

  private static final String ARROW = "→ ";

  private final FixCommands commands;

  /**
   * Creates a formatter.
   *
   * @param commands the commands that fix hints name
   */
  public ConsoleReport(final FixCommands commands) {
    this.commands = Objects.requireNonNull(commands, "commands");
  }

  /**
   * One reported line: state, subject and fix.
   *
   * @param state the state
   * @param subject the test or clause
   * @param fix the fix hint
   */
  private record Line(VerifyState state, String subject, String fix) {}

  /**
   * Formats a report.
   *
   * @param report the report
   * @return the console text
   */
  public String format(final VerifyReport report) {
    final List<Line> failing = lines(report, Outcome.FAIL);
    final List<Line> warnings = lines(report, Outcome.WARN);
    final StringBuilder out = new StringBuilder(256).append("Testotter: ");
    if (failing.isEmpty() && warnings.isEmpty()) {
      out.append("no problems");
    } else {
      final List<String> parts = new ArrayList<>();
      if (!failing.isEmpty()) {
        parts.add(plural(failing.size(), "problem"));
      }
      if (!warnings.isEmpty()) {
        parts.add(plural(warnings.size(), "warning"));
      }
      out.append(String.join(", ", parts));
    }
    out.append('\n');
    final List<Line> all = new ArrayList<>(failing);
    all.addAll(warnings);
    final int width = all.stream().mapToInt(l -> l.state().name().length()).max().orElse(0) + 2;
    for (final Line line : all) {
      out.append("  ")
          .append(pad(line.state().name(), width))
          .append(line.subject())
          .append('\n')
          .append(" ".repeat(width + 2))
          .append(ARROW)
          .append(line.fix())
          .append('\n');
    }
    for (final String test : report.baselineCanShrink()) {
      out.append("  info: baseline entry ")
          .append(test)
          .append(" has no test; ")
          .append(commands.baseline())
          .append(" shrinks the baseline\n");
    }
    return out.toString();
  }

  private List<Line> lines(final VerifyReport report, final Outcome outcome) {
    final List<Line> lines = new ArrayList<>();
    report.clauses().stream()
        .filter(clause -> clause.outcome() == outcome)
        .forEach(clause -> lines.add(clauseLine(clause)));
    report.tests().stream()
        .filter(test -> test.outcome() == outcome)
        .forEach(test -> lines.add(testLine(test.verdict())));
    lines.sort(Comparator.comparing(Line::state));
    return lines;
  }

  private Line clauseLine(final JudgedClause judged) {
    final ClauseVerdict verdict = judged.verdict();
    final String id = verdict.clause().value();
    final String clause = verdict.spec() + " " + id;
    final String subject =
        verdict.tests().size() == 1 ? simpleName(verdict.tests().get(0)) + " (" + id + ")" : clause;
    final String regenerate = commands.generate() + " --clause=" + id;
    final String fix =
        switch (verdict.state()) {
          case MISSING_TEST, SPEC_CHANGED -> regenerate;
          case INPUTS_CHANGED -> "steering, subject or support code changed; " + regenerate;
          case TEST_EDITED ->
              "change "
                  + verdict.spec()
                  + ", steering, or support code; then "
                  + commands.generate();
          case RENAME_PENDING -> commands.lock() + " or " + commands.generate() + " (no LLM call)";
          case DUPLICATE_TEST ->
              "keep one test with @TestotterClause(\""
                  + id
                  + "\"): "
                  + String.join(
                      ", ", verdict.tests().stream().map(ConsoleReport::simpleName).toList());
          case PENDING -> pendingFix(judged, regenerate);
          default -> regenerate;
        };
    return new Line(verdict.state(), subject, fix);
  }

  private static String pendingFix(final JudgedClause judged, final String regenerate) {
    final Pending pending = judged.verdict().pending().orElseThrow();
    return (judged.expired() ? "pending expired after " : "pending until ")
        + pending.until()
        + " ("
        + pending.ticket()
        + "); implement the clause, then "
        + regenerate;
  }

  private Line testLine(final TestVerdict verdict) {
    final String name = simpleName(verdict.test());
    final String subject = name + verdict.clause().map(c -> " (" + c + ")").orElse("");
    final String fix =
        switch (verdict.state()) {
          case CLAUSE_REMOVED -> "delete the test, or " + commands.generate() + " removes it";
          case ORPHAN_NEW, ORPHAN_BASELINE ->
              "add a clause, or " + commands.adopt() + " --test=" + name;
          case TEST_EDITED -> editedTestFix(verdict);
          default -> "exempt by @TestotterExempt or orphans.exclude";
        };
    return new Line(verdict.state(), subject, fix);
  }

  private String editedTestFix(final TestVerdict verdict) {
    if (verdict.clause().isEmpty()) {
      return "move it to the hand-written tests, or add a clause for it; then "
          + commands.generate();
    }
    return verdict
        .spec()
        .map(spec -> "the class is not the managed class of " + spec + "; move or delete the test")
        .orElse(
            "add a valid @TestotterSpec to the class, or move the test to the hand-written tests");
  }

  /** {@code com.acme.Outer$Inner#method} → {@code Outer$Inner#method}. */
  static String simpleName(final String testId) {
    final int hash = testId.indexOf('#');
    return testId.substring(testId.lastIndexOf('.', hash) + 1);
  }

  private static String pad(final String text, final int width) {
    return text + " ".repeat(width - text.length());
  }

  private static String plural(final int count, final String noun) {
    return count + " " + noun + (count == 1 ? "" : "s");
  }
}
