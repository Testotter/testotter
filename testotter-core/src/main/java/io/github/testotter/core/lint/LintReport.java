package io.github.testotter.core.lint;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import tools.jackson.core.util.DefaultIndenter;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Writes {@code lint.json} (LLD §6). */
public final class LintReport {

  /** Format version of {@code lint.json}. */
  public static final int FORMAT = 1;

  /** Pretty-prints with {@code \n} line breaks on every OS (the default uses the platform's). */
  private static final JsonMapper JSON =
      JsonMapper.builder()
          .defaultPrettyPrinter(
              new DefaultPrettyPrinter().withObjectIndenter(new DefaultIndenter("  ", "\n")))
          .build();

  private LintReport() {}

  /**
   * Renders findings as {@code lint.json}.
   *
   * @param findings the findings, in report order
   * @return pretty-printed JSON ending with a line break
   */
  public static String toJson(final List<LintFinding> findings) {
    final ObjectNode root = JSON.createObjectNode();
    root.put("format", FORMAT);
    root.put("errors", count(findings, Severity.ERROR));
    root.put("warnings", count(findings, Severity.WARN));
    final ArrayNode array = root.putArray("findings");
    for (final LintFinding finding : findings) {
      array
          .addObject()
          .put("ruleId", finding.ruleId())
          .put("severity", finding.severity().name().toLowerCase(Locale.ROOT))
          .put("path", finding.path())
          .put("line", finding.line())
          .put("message", finding.message())
          .put("fixable", finding.fix().isPresent());
    }
    return JSON.writerWithDefaultPrettyPrinter().writeValueAsString(root) + "\n";
  }

  /**
   * Writes {@code lint.json}, creating parent directories.
   *
   * @param file the target file
   * @param findings the findings, in report order
   * @throws IOException if the file cannot be written
   */
  public static void write(final Path file, final List<LintFinding> findings) throws IOException {
    final Path parent = file.toAbsolutePath().getParent();
    Files.createDirectories(parent);
    Files.writeString(file, toJson(findings), StandardCharsets.UTF_8);
  }

  private static int count(final List<LintFinding> findings, final Severity severity) {
    return (int) findings.stream().filter(finding -> finding.severity() == severity).count();
  }
}
