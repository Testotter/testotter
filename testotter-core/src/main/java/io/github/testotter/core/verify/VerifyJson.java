package io.github.testotter.core.verify;

import io.github.testotter.model.Pending;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import tools.jackson.core.util.DefaultIndenter;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Writes {@code build/testotter/verify/verify.json} (LLD §12.4), read by coverage (§13). */
public final class VerifyJson {

  /** Format version of {@code verify.json}. */
  public static final int FORMAT = 1;

  /** Pretty-prints with {@code \n} line breaks on every OS (the default uses the platform's). */
  private static final JsonMapper JSON =
      JsonMapper.builder()
          .defaultPrettyPrinter(
              new DefaultPrettyPrinter().withObjectIndenter(new DefaultIndenter("  ", "\n")))
          .build();

  private VerifyJson() {}

  /**
   * Renders a report as {@code verify.json}.
   *
   * @param report the report
   * @return pretty-printed JSON ending with a line break
   */
  public static String toJson(final VerifyReport report) {
    final ObjectNode root = JSON.createObjectNode();
    root.put("format", FORMAT);
    root.put("evaluationDate", report.evaluationDate().toString());
    root.put("failed", report.failed());
    counts(root.putObject("failing"), report.counts(Outcome.FAIL));
    counts(root.putObject("warnings"), report.counts(Outcome.WARN));
    final ArrayNode clauses = root.putArray("clauses");
    for (final JudgedClause judged : report.clauses()) {
      final ClauseVerdict verdict = judged.verdict();
      final ObjectNode clause =
          clauses
              .addObject()
              .put("spec", verdict.spec())
              .put("clause", verdict.clause().value())
              .put("state", verdict.state().name())
              .put("outcome", name(judged.outcome()));
      final ArrayNode tests = clause.putArray("tests");
      verdict.tests().forEach(tests::add);
      pending(clause, verdict.pending(), judged.expired());
    }
    final ArrayNode tests = root.putArray("tests");
    for (final JudgedTest judged : report.tests()) {
      final TestVerdict verdict = judged.verdict();
      final ObjectNode test =
          tests
              .addObject()
              .put("test", verdict.test())
              .put("state", verdict.state().name())
              .put("outcome", name(judged.outcome()))
              .put("managed", verdict.managed());
      verdict.spec().ifPresentOrElse(spec -> test.put("spec", spec), () -> test.putNull("spec"));
      verdict
          .clause()
          .ifPresentOrElse(c -> test.put("clause", c.value()), () -> test.putNull("clause"));
    }
    final ArrayNode shrink = root.putArray("baselineCanShrink");
    report.baselineCanShrink().forEach(shrink::add);
    return JSON.writerWithDefaultPrettyPrinter().writeValueAsString(root) + "\n";
  }

  /**
   * Writes {@code verify.json}, creating parent directories.
   *
   * @param file the target file
   * @param report the report
   * @throws IOException if the file cannot be written
   */
  public static void write(final Path file, final VerifyReport report) throws IOException {
    Files.createDirectories(file.toAbsolutePath().getParent());
    Files.writeString(file, toJson(report), StandardCharsets.UTF_8);
  }

  private static void counts(final ObjectNode node, final Map<VerifyState, Integer> counts) {
    counts.forEach((state, count) -> node.put(state.name(), count));
  }

  private static void pending(
      final ObjectNode clause, final Optional<Pending> pending, final boolean expired) {
    if (pending.isEmpty()) {
      clause.putNull("pending");
      return;
    }
    clause
        .putObject("pending")
        .put("ticket", pending.get().ticket())
        .put("until", pending.get().until().toString())
        .put("expired", expired);
  }

  private static String name(final Outcome outcome) {
    return outcome.name().toLowerCase(Locale.ROOT);
  }
}
