package io.github.testotter.core.spec;

import io.github.testotter.core.spec.FrontMatterError.Kind;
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
import org.snakeyaml.engine.v2.nodes.ScalarNode;
import org.snakeyaml.engine.v2.schema.CoreSchema;

/**
 * Parses the YAML front matter at the start of a spec file (LLD §5.2).
 *
 * <p>Front matter is the text between a first line {@code ---} and the next line {@code ---}. A
 * file is a spec only if its front matter is a mapping with the key {@code testotter}; other files
 * (READMEs, notes) are not specs. When the YAML cannot be parsed, a top-level line starting with
 * {@code testotter:} decides, so a broken spec is reported instead of silently skipped.
 */
public final class FrontMatterParser {

  private static final String DELIMITER = "---";
  private static final String FORMAT_KEY = "testotter";
  private static final Pattern FORMAT_LINE = Pattern.compile("^testotter\\s*:");
  private static final Pattern LINE_BREAK = Pattern.compile("\\R");
  private static final char BYTE_ORDER_MARK = '\uFEFF';

  private FrontMatterParser() {}

  /**
   * Parses the front matter of a spec file.
   *
   * @param text the content of the file
   * @return the result, or empty if the file is not a spec (no front matter or no {@code testotter}
   *     key)
   */
  public static Optional<FrontMatterResult> parse(final String text) {
    final String content =
        !text.isEmpty() && text.charAt(0) == BYTE_ORDER_MARK ? text.substring(1) : text;
    final String[] lines = LINE_BREAK.split(content, -1);
    if (!isDelimiter(lines[0])) {
      return Optional.empty();
    }
    int close = 1;
    while (close < lines.length && !isDelimiter(lines[close])) {
      close++;
    }
    final List<String> yamlLines = Arrays.asList(lines).subList(1, close);
    if (close == lines.length) {
      return mentionsFormatKey(yamlLines)
          ? invalid(Kind.UNTERMINATED, 1, "front matter has no closing ---", lines.length + 1)
          : Optional.empty();
    }
    return parseYaml(yamlLines, close + 2);
  }

  private static Optional<FrontMatterResult> parseYaml(
      final List<String> yamlLines, final int bodyLine) {
    final Optional<Node> root;
    try {
      root = compose(String.join("\n", yamlLines));
    } catch (MarkedYamlEngineException e) {
      final int line = e.getProblemMark().map(ErrorCollector::fileLine).orElse(1);
      return malformed(yamlLines, line, e.getProblem(), bodyLine);
    } catch (YamlEngineException e) {
      return malformed(yamlLines, 1, e.getMessage(), bodyLine);
    }
    return root.filter(MappingNode.class::isInstance)
        .map(MappingNode.class::cast)
        .filter(FrontMatterParser::hasFormatKey)
        .map(mapping -> new FrontMatterReader().read(mapping, bodyLine));
  }

  private static Optional<Node> compose(final String yaml) {
    final LoadSettings settings = LoadSettings.builder().setSchema(new CoreSchema()).build();
    return new Compose(settings).composeString(yaml);
  }

  private static Optional<FrontMatterResult> malformed(
      final List<String> yamlLines, final int line, final String problem, final int bodyLine) {
    return mentionsFormatKey(yamlLines)
        ? invalid(Kind.MALFORMED_YAML, line, "malformed YAML: " + problem, bodyLine)
        : Optional.empty();
  }

  private static Optional<FrontMatterResult> invalid(
      final Kind kind, final int line, final String message, final int bodyLine) {
    return Optional.of(
        new FrontMatterResult.Invalid(
            List.of(new FrontMatterError(kind, "", line, message)), bodyLine));
  }

  private static boolean hasFormatKey(final MappingNode mapping) {
    return mapping.getValue().stream()
        // The engine rejects non-scalar keys while composing.
        .anyMatch(tuple -> FORMAT_KEY.equals(((ScalarNode) tuple.getKeyNode()).getValue()));
  }

  private static boolean mentionsFormatKey(final List<String> yamlLines) {
    return yamlLines.stream().anyMatch(line -> FORMAT_LINE.matcher(line).find());
  }

  private static boolean isDelimiter(final String line) {
    return DELIMITER.equals(line.stripTrailing());
  }
}
