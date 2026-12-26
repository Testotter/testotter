package io.github.testotter.core.coverage;

import io.github.testotter.model.LineRole;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Consumer;

/** The Cobertura lines of one or more specs, with their counts and rates (LLD §11.4). */
final class CoberturaLines {

  private final SortedMap<String, CoberturaLine> lines = new TreeMap<>();

  /** Adds the lines of a clause; {@code asserted} holds the lines of its asserted Then steps. */
  void add(final ClauseCoverage coverage, final Set<Integer> asserted) {
    final boolean covered =
        coverage.level() == CoverageLevel.L2 || coverage.level() == CoverageLevel.L3;
    coverage
        .lines()
        .forEach((number, role) -> {
          final boolean branch = role == LineRole.THEN;
          final CoberturaLine line =
              new CoberturaLine(
                  number, covered, branch, branch && covered && asserted.contains(number));
          lines.put(coverage.spec() + "#" + "%09d".formatted(number), line);
        });
  }

  void addAll(final CoberturaLines other) {
    lines.putAll(other.lines);
  }

  void forEach(final Consumer<CoberturaLine> action) {
    lines.values().forEach(action);
  }

  int linesValid() {
    return lines.size();
  }

  int linesCovered() {
    return (int) lines.values().stream().filter(CoberturaLine::hit).count();
  }

  int branchesValid() {
    return (int) lines.values().stream().filter(CoberturaLine::branch).count();
  }

  int branchesCovered() {
    return (int) lines.values().stream().filter(CoberturaLine::conditionCovered).count();
  }

  String lineRate() {
    return rate(linesCovered(), linesValid());
  }

  String branchRate() {
    return rate(branchesCovered(), branchesValid());
  }

  private static String rate(final int covered, final int valid) {
    return Double.toString(valid == 0 ? 1.0 : (double) covered / valid);
  }

  /** One {@code <line>}: hit when the clause is L2 or L3; Then lines are branches. */
  record CoberturaLine(int number, boolean hit, boolean branch, boolean conditionCovered) {

    String xml() {
      final String hits = "<line number=\"%d\" hits=\"%d\"".formatted(number, hit ? 1 : 0);
      if (!branch) {
        return hits + "/>";
      }
      return hits
          + " branch=\"true\" condition-coverage=\""
          + (conditionCovered ? "100% (1/1)" : "0% (0/1)")
          + "\"/>";
    }
  }
}
