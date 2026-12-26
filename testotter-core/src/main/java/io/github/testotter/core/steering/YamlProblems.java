package io.github.testotter.core.steering;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.snakeyaml.engine.v2.exceptions.Mark;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.nodes.ScalarNode;
import org.snakeyaml.engine.v2.nodes.SequenceNode;
import org.snakeyaml.engine.v2.nodes.Tag;

/** Typed access to steering front matter nodes; problems are collected with file lines. */
final class YamlProblems {

  /** Front matter YAML starts on line 2 of the file; YAML marks count lines from 0. */
  static final int FIRST_YAML_LINE = 2;

  private final String origin;
  private final List<SteeringError> errors = new ArrayList<>();

  YamlProblems(final String origin) {
    this.origin = origin;
  }

  static int fileLine(final Mark mark) {
    return mark.getLine() + FIRST_YAML_LINE;
  }

  static int line(final Node node) {
    return node.getStartMark().map(YamlProblems::fileLine).orElse(1);
  }

  static boolean isNull(final Node node) {
    return Tag.NULL.equals(node.getTag());
  }

  void report(final int line, final String message) {
    errors.add(new SteeringError(origin, line, message));
  }

  void report(final Node node, final String message) {
    report(line(node), message);
  }

  Optional<String> scalar(final Node node, final String message) {
    if (node instanceof ScalarNode scalar && !isNull(scalar)) {
      return Optional.of(scalar.getValue());
    }
    report(node, message);
    return Optional.empty();
  }

  List<Node> sequence(final Node node, final String key) {
    if (node instanceof SequenceNode sequence) {
      return sequence.getValue();
    }
    report(node, "'" + key + "' must be a list");
    return List.of();
  }

  /** Throws if any problem was reported. */
  void throwIfAny() {
    if (!errors.isEmpty()) {
      throw new InvalidSteeringException(
          errors.stream().sorted(Comparator.comparingInt(SteeringError::line)).toList());
    }
  }
}
