package io.github.testotter.cli;

import io.github.testotter.engine.BaselineResult;
import io.github.testotter.engine.ImpactCause;
import io.github.testotter.engine.ImpactEntry;
import io.github.testotter.engine.ImpactResult;
import io.github.testotter.engine.LockRefusal;
import io.github.testotter.engine.LockResult;
import io.github.testotter.engine.config.EffectiveConfig;
import io.github.testotter.model.ClauseId;
import java.util.List;
import java.util.Locale;
import tools.jackson.core.util.DefaultIndenter;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The JSON of the results that have no report document (LLD §27): pretty-printed like the reports,
 * with {@code \n} line breaks on every OS, {@code "format" : 1} first and a trailing line break.
 */
final class ResultJson {

  /** Format version of the result documents. */
  static final int FORMAT = 1;

  private static final JsonMapper JSON =
      JsonMapper.builder()
          .defaultPrettyPrinter(
              new DefaultPrettyPrinter().withObjectIndenter(new DefaultIndenter("  ", "\n")))
          .build();

  private ResultJson() {}

  static String baseline(final BaselineResult result) {
    final ObjectNode root = root();
    root.put("file", result.file());
    strings(root.putArray("tests"), List.copyOf(result.baseline().tests()));
    strings(root.putArray("added"), result.added());
    strings(root.putArray("removed"), result.removed());
    return write(root);
  }

  static String lock(final LockResult result) {
    final ObjectNode root = root();
    root.put("spec", result.spec());
    root.put("failed", result.failed());
    strings(root.putArray("locked"), result.locked().stream().map(ClauseId::value).toList());
    final ArrayNode refused = root.putArray("refused");
    for (final LockRefusal refusal : result.refused()) {
      refused.addObject().put("clause", refusal.clause().value()).put("reason", refusal.reason());
    }
    return write(root);
  }

  static String impact(final ImpactResult result) {
    final ObjectNode root = root();
    final ArrayNode clauses = root.putArray("clauses");
    for (final ImpactEntry entry : result.clauses()) {
      final ObjectNode clause =
          clauses.addObject().put("spec", entry.spec()).put("clause", entry.clause().value());
      strings(clause.putArray("causes"), entry.causes().stream().map(ResultJson::cause).toList());
    }
    return write(root);
  }

  static String config(final EffectiveConfig config) {
    final ObjectNode root = root();
    final ArrayNode values = root.putArray("values");
    config
        .values()
        .forEach((key, value) ->
            values
                .addObject()
                .put("key", key)
                .put("value", value.text())
                .put("source", String.valueOf(value.source())));
    return write(root);
  }

  /** A cause in lower case, as in the text output. */
  static String cause(final ImpactCause cause) {
    return cause.name().toLowerCase(Locale.ROOT);
  }

  private static ObjectNode root() {
    final ObjectNode root = JSON.createObjectNode();
    root.put("format", FORMAT);
    return root;
  }

  private static void strings(final ArrayNode array, final List<String> values) {
    values.forEach(array::add);
  }

  private static String write(final ObjectNode root) {
    return JSON.writerWithDefaultPrettyPrinter().writeValueAsString(root) + "\n";
  }
}
