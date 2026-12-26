package io.github.testotter.core.coverage;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import tools.jackson.core.util.DefaultIndenter;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Writes {@code build/testotter/coverage/coverage.json} (LLD §11.3). */
public final class CoverageJson {

  /** Format version of {@code coverage.json}. */
  public static final int FORMAT = 1;

  /** Pretty-prints with {@code \n} line breaks on every OS (the default uses the platform's). */
  private static final JsonMapper JSON =
      JsonMapper.builder()
          .defaultPrettyPrinter(
              new DefaultPrettyPrinter().withObjectIndenter(new DefaultIndenter("  ", "\n")))
          .build();

  private CoverageJson() {}

  /**
   * Renders a report as {@code coverage.json}.
   *
   * @param report the report
   * @return pretty-printed JSON ending with a line break
   */
  public static String toJson(final CoverageReport report) {
    final ObjectNode root = JSON.createObjectNode();
    root.put("testotterCoverage", FORMAT);
    final ObjectNode summary = root.putObject("summary").put("clauses", report.clauses().size());
    for (final CoverageLevel level : CoverageLevel.values()) {
      summary.put(level.name(), report.count(level));
    }
    summary.put("strongRatio", ratio(report.strongRatio()));
    summary.put("passingRatio", ratio(report.passingRatio()));
    final ArrayNode specs = root.putArray("specs");
    final Map<String, ArrayNode> clausesBySpec = new HashMap<>();
    for (final ClauseCoverage clause : report.clauses()) {
      final ArrayNode clauses =
          clausesBySpec.computeIfAbsent(
              clause.spec(), path -> specs.addObject().put("path", path).putArray("clauses"));
      clause(clauses.addObject(), clause);
    }
    return JSON.writerWithDefaultPrettyPrinter().writeValueAsString(root) + "\n";
  }

  /**
   * Reads a {@code coverage.json} document; the summary is derived again from the clauses.
   *
   * @param json the document
   * @return the report
   * @throws io.github.testotter.model.TestotterException {@code TOE-503} if the document is
   *     malformed or has another format
   */
  public static CoverageReport read(final String json) {
    return CoverageJsonReader.read(json);
  }

  /**
   * Writes {@code coverage.json}, creating parent directories.
   *
   * @param file the target file
   * @param report the report
   * @throws IOException if the file cannot be written
   */
  public static void write(final Path file, final CoverageReport report) throws IOException {
    Files.createDirectories(file.toAbsolutePath().getParent());
    Files.writeString(file, toJson(report), StandardCharsets.UTF_8);
  }

  private static void clause(final ObjectNode node, final ClauseCoverage clause) {
    node.put("id", clause.clause().value())
        .put("level", clause.level().name())
        .put("state", clause.state().name());
    final ArrayNode tests = node.putArray("tests");
    for (final CoveredTest test : clause.tests()) {
      final ObjectNode entry = tests.addObject().put("test", test.id());
      test.file().ifPresentOrElse(file -> entry.put("file", file), () -> entry.putNull("file"));
    }
    clause
        .result()
        .ifPresentOrElse(result -> node.put("result", result.name()), () -> node.putNull("result"));
    final ArrayNode asserted = node.putArray("assertedThenLines");
    clause.assertedThenLines().forEach(asserted::add);
    final ObjectNode lines = node.putObject("lines");
    clause.lines().forEach((line, role) -> lines.put(Integer.toString(line), role.name()));
  }

  private static BigDecimal ratio(final double ratio) {
    return BigDecimal.valueOf(ratio).setScale(2, RoundingMode.HALF_UP);
  }
}
