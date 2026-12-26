package io.github.testotter.core.steering;

import io.github.testotter.core.steering.LintCheck.ForbidAnnotation;
import io.github.testotter.core.steering.LintCheck.ForbidCall;
import io.github.testotter.core.steering.LintCheck.ForbidImport;
import io.github.testotter.core.steering.LintCheck.MaxTimeoutSeconds;
import io.github.testotter.core.steering.LintCheck.RequireImport;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.snakeyaml.engine.v2.nodes.MappingNode;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.nodes.NodeTuple;
import org.snakeyaml.engine.v2.nodes.ScalarNode;
import org.snakeyaml.engine.v2.nodes.Tag;

/** Reads a rule's {@code lint} mapping (LLD §7.1). */
final class LintCheckReader {

  private static final Pattern DECIMAL = Pattern.compile("\\d{1,9}");
  private static final Map<String, Function<String, LintCheck>> PATTERN_CHECKS =
      Map.of(
          "forbidImport", ForbidImport::new,
          "forbidCall", ForbidCall::new,
          "forbidAnnotation", ForbidAnnotation::new,
          "requireImport", RequireImport::new);
  private static final String MAX_TIMEOUT = "maxTimeoutSeconds";
  private static final String CHECK_NAMES =
      "forbidImport, forbidCall, forbidAnnotation, requireImport or maxTimeoutSeconds";

  private final YamlProblems problems;

  LintCheckReader(final YamlProblems problems) {
    this.problems = problems;
  }

  Optional<LintCheck> read(final Node node) {
    if (!(node instanceof MappingNode mapping) || mapping.getValue().size() != 1) {
      problems.report(
          node, "'lint' must be a mapping with exactly one check (" + CHECK_NAMES + ")");
      return Optional.empty();
    }
    final NodeTuple tuple = mapping.getValue().get(0);
    // The engine rejects non-scalar keys while composing.
    final String check = ((ScalarNode) tuple.getKeyNode()).getValue();
    final Node value = tuple.getValueNode();
    if (MAX_TIMEOUT.equals(check)) {
      return seconds(value);
    }
    final Function<String, LintCheck> factory = PATTERN_CHECKS.get(check);
    if (factory == null) {
      problems.report(
          tuple.getKeyNode(), "unknown lint check '" + check + "' (expected " + CHECK_NAMES + ")");
      return Optional.empty();
    }
    final Optional<String> pattern =
        problems.scalar(value, "'" + check + "' must be a pattern string");
    if (pattern.isPresent() && pattern.get().isBlank()) {
      problems.report(value, "'" + check + "' must not be blank");
      return Optional.empty();
    }
    return pattern.map(factory);
  }

  private Optional<LintCheck> seconds(final Node node) {
    if (node instanceof ScalarNode scalar
        && Tag.INT.equals(scalar.getTag())
        && DECIMAL.matcher(scalar.getValue()).matches()
        && Integer.parseInt(scalar.getValue()) >= 1) {
      return Optional.of(new MaxTimeoutSeconds(Integer.parseInt(scalar.getValue())));
    }
    problems.report(node, "'" + MAX_TIMEOUT + "' must be a positive integer");
    return Optional.empty();
  }
}
