package io.github.testotter.generate.write;

import io.github.testotter.generate.GenerateErrors;
import io.github.testotter.generate.orchestrate.Timings;
import io.github.testotter.spi.generate.ClauseResult;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import tools.jackson.core.util.DefaultIndenter;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Renders the generation report (LLD §10.7): {@code report.json}, which the engine publishes, and
 * {@code build/testotter/generate/report.md}, which generation writes. Both use {@code \n} line
 * breaks on every OS.
 */
public final class ReportWriter {

  /** Format version of {@code report.json}. */
  public static final int FORMAT = 1;

  private static final JsonMapper JSON =
      JsonMapper.builder()
          .defaultPrettyPrinter(
              new DefaultPrettyPrinter().withObjectIndenter(new DefaultIndenter("  ", "\n")))
          .build();

  private ReportWriter() {}

  /**
   * Renders {@code report.json}.
   *
   * @param report the report
   * @return pretty-printed JSON ending with a line break
   */
  public static String json(final GenerateReport report) {
    final ObjectNode root = JSON.createObjectNode();
    root.put("format", FORMAT);
    root.put("dryRun", report.dryRun());
    final ArrayNode clauses = root.putArray("clauses");
    for (final ReportRow row : report.rows()) {
      final ClauseResult result = row.result();
      final ObjectNode clause =
          clauses
              .addObject()
              .put("spec", result.specPath())
              .put("clause", result.clause().value())
              .put("status", result.status().name());
      result
          .detail()
          .ifPresentOrElse(detail -> clause.put("detail", detail), () -> clause.putNull("detail"));
      clause.put("attempts", row.attempts());
      row.questions().forEach(clause.putArray("questions")::add);
      row.feedback().forEach(clause.putArray("feedback")::add);
      clause.put("fixtureChanged", row.fixtureChanged());
    }
    root.putObject("usage")
        .put("inputTokens", report.usage().inputTokens())
        .put("outputTokens", report.usage().outputTokens())
        .put("costUsd", report.usage().costUsd().toPlainString());
    final Timings timings = report.timings();
    root.putObject("timingsMs")
        .put("context", timings.context().toMillis())
        .put("agent", timings.agent().toMillis())
        .put("compile", timings.compile().toMillis())
        .put("run", timings.run().toMillis());
    return JSON.writerWithDefaultPrettyPrinter().writeValueAsString(root) + "\n";
  }

  /**
   * Renders {@code report.md}.
   *
   * @param report the report
   * @return Markdown ending with a line break
   */
  public static String markdown(final GenerateReport report) {
    final StringBuilder out = new StringBuilder(1024).append("# Testotter generate\n\n");
    if (report.dryRun()) {
      out.append("Dry run: no agent was called and no file was written.\n\n");
    }
    out.append(report.summary()).append("\n\n");
    if (report.rows().isEmpty()) {
      return out.append("Nothing to generate.\n").toString();
    }
    out.append("| Spec | Clause | Status | Detail |\n|---|---|---|---|\n");
    for (final ReportRow row : report.rows()) {
      final ClauseResult result = row.result();
      out.append("| ")
          .append(cell(result.specPath()))
          .append(" | ")
          .append(result.clause().value())
          .append(" | ")
          .append(result.status().name())
          .append(" | ")
          .append(cell(result.detail().orElse("")))
          .append(" |\n");
    }
    for (final ReportRow row : report.rows()) {
      if (!row.questions().isEmpty() || !row.feedback().isEmpty() || row.fixtureChanged()) {
        out.append("\n## ")
            .append(row.result().clause().value())
            .append(" (")
            .append(row.result().specPath())
            .append(")\n\n");
        if (row.fixtureChanged()) {
          out.append("The agent changed the fixture code of the class.\n\n");
        }
        row.questions()
            .forEach(question -> out.append("- Question: ").append(question).append('\n'));
        row.feedback()
            .forEach(problem -> out.append("```text\n").append(problem.strip()).append("\n```\n"));
      }
    }
    return out.toString();
  }

  /**
   * Writes {@code generate/report.md} below the output directory.
   *
   * @param outputDir {@code build/testotter}
   * @param report the report
   * @throws io.github.testotter.model.TestotterException {@code TOE-908} if it cannot be written
   */
  public static void writeMarkdown(final Path outputDir, final GenerateReport report) {
    final Path file = outputDir.resolve("generate/report.md");
    try {
      Files.createDirectories(file.getParent());
      Files.writeString(file, markdown(report), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw GenerateErrors.unwritable(file.toString().replace('\\', '/'), e);
    }
  }

  private static String cell(final String text) {
    return text.replace("\\", "\\\\").replace("|", "\\|").replaceAll("\\R", " ");
  }
}
