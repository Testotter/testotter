package io.github.testotter.core.spec;

import io.github.testotter.core.spec.FrontMatterError.Kind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.snakeyaml.engine.v2.exceptions.Mark;
import org.snakeyaml.engine.v2.nodes.Node;

/** Collects front matter errors with file line numbers. Not thread-safe. */
final class ErrorCollector {

  /** Front matter YAML starts on line 2 of the file; YAML marks count lines from 0. */
  private static final int FIRST_YAML_LINE = 2;

  private final List<FrontMatterError> errors = new ArrayList<>();

  /**
   * Converts a YAML mark to a 1-based line of the spec file.
   *
   * @param mark position inside the front matter YAML
   * @return the file line
   */
  static int fileLine(final Mark mark) {
    return mark.getLine() + FIRST_YAML_LINE;
  }

  static int line(final Node node) {
    return node.getStartMark().map(ErrorCollector::fileLine).orElse(1);
  }

  void add(final Kind kind, final String key, final int line, final String message) {
    errors.add(new FrontMatterError(kind, key, line, message));
  }

  void add(final Kind kind, final String key, final Node node, final String message) {
    add(kind, key, line(node), message);
  }

  boolean has(final String key) {
    return errors.stream().anyMatch(error -> error.key().equals(key));
  }

  boolean isEmpty() {
    return errors.isEmpty();
  }

  List<FrontMatterError> sorted() {
    return errors.stream().sorted(Comparator.comparingInt(FrontMatterError::line)).toList();
  }
}
