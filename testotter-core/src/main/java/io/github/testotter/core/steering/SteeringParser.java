package io.github.testotter.core.steering;

import io.github.testotter.spi.steering.RuleSetDocument;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.api.lowlevel.Compose;
import org.snakeyaml.engine.v2.exceptions.MarkedYamlEngineException;
import org.snakeyaml.engine.v2.exceptions.YamlEngineException;
import org.snakeyaml.engine.v2.nodes.MappingNode;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.schema.CoreSchema;

/**
 * Parses a steering file: YAML front matter between {@code ---} lines, then the markdown guidance
 * (LLD §7.1).
 */
public final class SteeringParser {

  private static final String DELIMITER = "---";
  private static final Pattern LINE_BREAK = Pattern.compile("\\R");
  private static final Pattern LEADING_BLANK_LINES = Pattern.compile("^(?:[ \\t]*+\\n)++");
  private static final char BYTE_ORDER_MARK = '\uFEFF';

  private SteeringParser() {}

  /**
   * Parses a steering file.
   *
   * @param document the file content and its origin
   * @return the rule set
   * @throws InvalidSteeringException listing every problem with its file line
   */
  public static RuleSet parse(final RuleSetDocument document) {
    final String origin = document.origin();
    final String text = document.content();
    final String content =
        !text.isEmpty() && text.charAt(0) == BYTE_ORDER_MARK ? text.substring(1) : text;
    final String[] lines = LINE_BREAK.split(content, -1);
    if (!isDelimiter(lines[0])) {
      throw fail(origin, 1, "a steering file must start with front matter (---)");
    }
    int close = 1;
    while (close < lines.length && !isDelimiter(lines[close])) {
      close++;
    }
    if (close == lines.length) {
      throw fail(origin, 1, "front matter has no closing ---");
    }
    final MappingNode mapping = mapping(origin, Arrays.asList(lines).subList(1, close));
    final String body =
        LEADING_BLANK_LINES
            .matcher(String.join("\n", Arrays.asList(lines).subList(close + 1, lines.length)))
            .replaceFirst("")
            .stripTrailing();
    return new RuleSetReader(origin).read(mapping, body);
  }

  private static MappingNode mapping(final String origin, final List<String> yamlLines) {
    final Optional<Node> root;
    try {
      final LoadSettings settings = LoadSettings.builder().setSchema(new CoreSchema()).build();
      root = new Compose(settings).composeString(String.join("\n", yamlLines));
    } catch (MarkedYamlEngineException e) {
      final int line = e.getProblemMark().map(YamlProblems::fileLine).orElse(1);
      throw fail(origin, line, "malformed YAML: " + e.getProblem(), e);
    } catch (YamlEngineException e) {
      throw fail(origin, 1, "malformed YAML: " + e.getMessage(), e);
    }
    return root.filter(MappingNode.class::isInstance)
        .map(MappingNode.class::cast)
        .orElseThrow(() -> fail(origin, 2, "front matter must be a YAML mapping"));
  }

  private static InvalidSteeringException fail(
      final String origin, final int line, final String message) {
    return new InvalidSteeringException(List.of(new SteeringError(origin, line, message)));
  }

  private static InvalidSteeringException fail(
      final String origin, final int line, final String message, final Exception cause) {
    return new InvalidSteeringException(List.of(new SteeringError(origin, line, message)), cause);
  }

  private static boolean isDelimiter(final String line) {
    return DELIMITER.equals(line.stripTrailing());
  }
}
