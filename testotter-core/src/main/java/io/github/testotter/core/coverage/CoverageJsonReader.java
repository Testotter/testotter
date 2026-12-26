package io.github.testotter.core.coverage;

import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.LineRole;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Reads {@code coverage.json} back into a {@link CoverageReport} (LLD §11.3, §23.6). */
final class CoverageJsonReader {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private CoverageJsonReader() {}

  static CoverageReport read(final String json) {
    final JsonNode root;
    try {
      root = JSON.readTree(json);
    } catch (JacksonException e) {
      throw CoverageErrors.malformedJson("not valid JSON: " + e.getOriginalMessage(), e);
    }
    final JsonNode format = root.get("testotterCoverage");
    if (format == null || !format.isInt() || format.asInt() != CoverageJson.FORMAT) {
      throw CoverageErrors.malformedJson(
          "expected \"testotterCoverage\": " + CoverageJson.FORMAT + ", found " + format, null);
    }
    final List<ClauseCoverage> clauses = new ArrayList<>();
    for (final JsonNode spec : array(root, "specs")) {
      final String path = text(spec, "path");
      for (final JsonNode clause : array(spec, "clauses")) {
        clauses.add(clause(path, clause));
      }
    }
    return new CoverageReport(clauses);
  }

  private static ClauseCoverage clause(final String spec, final JsonNode node) {
    final String id = text(node, "id");
    if (!ClauseId.isValid(id)) {
      throw CoverageErrors.malformedJson("invalid clause ID \"" + id + "\"", null);
    }
    final List<CoveredTest> tests = new ArrayList<>();
    for (final JsonNode test : array(node, "tests")) {
      tests.add(new CoveredTest(text(test, "test"), optionalText(test, "file")));
    }
    final Optional<String> result = optionalText(node, "result");
    return new ClauseCoverage(
        spec,
        new ClauseId(id),
        constant(VerifyState.class, text(node, "state")),
        tests,
        result.map(name -> constant(RunResult.class, name)),
        constant(CoverageLevel.class, text(node, "level")),
        lines(node),
        asserted(node));
  }

  private static Map<Integer, LineRole> lines(final JsonNode clause) {
    final JsonNode lines = clause.get("lines");
    if (lines == null || !lines.isObject()) {
      throw missing("lines", "an object");
    }
    final Map<Integer, LineRole> roles = new HashMap<>();
    for (final Map.Entry<String, JsonNode> line : lines.properties()) {
      if (!line.getValue().isString()) {
        throw missing("lines." + line.getKey(), "a string");
      }
      roles.put(lineNumber(line.getKey()), constant(LineRole.class, line.getValue().asString()));
    }
    return roles;
  }

  private static int lineNumber(final String key) {
    try {
      return Integer.parseInt(key);
    } catch (NumberFormatException e) {
      throw CoverageErrors.malformedJson("line \"" + key + "\" is not a number", e);
    }
  }

  private static Set<Integer> asserted(final JsonNode clause) {
    final Set<Integer> lines = new HashSet<>();
    for (final JsonNode line : array(clause, "assertedThenLines")) {
      if (!line.isInt()) {
        throw missing("assertedThenLines", "a list of line numbers");
      }
      lines.add(line.asInt());
    }
    return lines;
  }

  private static JsonNode array(final JsonNode node, final String name) {
    final JsonNode value = node.get(name);
    if (value == null || !value.isArray()) {
      throw missing(name, "a list");
    }
    return value;
  }

  private static String text(final JsonNode node, final String name) {
    final JsonNode value = node.get(name);
    if (value == null || !value.isString()) {
      throw missing(name, "a string");
    }
    return value.asString();
  }

  private static Optional<String> optionalText(final JsonNode node, final String name) {
    final JsonNode value = node.get(name);
    if (value != null && value.isNull()) {
      return Optional.empty();
    }
    return Optional.of(text(node, name));
  }

  private static <E extends Enum<E>> E constant(final Class<E> type, final String name) {
    try {
      return Enum.valueOf(type, name);
    } catch (IllegalArgumentException e) {
      throw CoverageErrors.malformedJson(
          "unknown " + type.getSimpleName() + " \"" + name + "\"", e);
    }
  }

  private static RuntimeException missing(final String name, final String expected) {
    return CoverageErrors.malformedJson("\"" + name + "\" must be " + expected, null);
  }
}
