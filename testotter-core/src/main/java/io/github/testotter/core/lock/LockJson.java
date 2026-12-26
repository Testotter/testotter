package io.github.testotter.core.lock;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.TestotterException;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Reads and writes the lock file JSON (LLD §11.1). */
final class LockJson {

  private static final String FORMAT_KEY = "testotterLock";

  private LockJson() {}

  static String write(final LockFile lock) {
    final ObjectNode root = StableJson.MAPPER.createObjectNode();
    root.put(FORMAT_KEY, LockFile.FORMAT);
    root.put("spec", lock.spec());
    root.put("testClass", lock.testClass());
    root.put("fixtureHash", lock.fixtureHash());
    final ObjectNode clauses = root.putObject("clauses");
    lock.clauses().forEach((id, entry) -> clauses.set(id.value(), entry(entry)));
    return StableJson.write(root);
  }

  private static ObjectNode entry(final LockEntry entry) {
    final ObjectNode node = StableJson.MAPPER.createObjectNode();
    node.put("clauseHash", entry.clauseHash());
    node.put("inputsHash", entry.inputsHash());
    node.put("test", entry.test());
    node.put("testHash", entry.testHash());
    final ArrayNode steps = node.putArray("assertedThenSteps");
    entry.assertedThenSteps().forEach(steps::add);
    final ArrayNode previous = node.putArray("previousIds");
    entry.previousIds().forEach(id -> previous.add(id.value()));
    final Provenance p = entry.provenance();
    node.putObject("provenance")
        .put("agent", p.agent())
        .put("model", p.model())
        .put("templateId", p.templateId())
        .put("steeringHash", p.steeringHash())
        .put("subjectHash", p.subjectHash())
        .put("supportHash", p.supportHash())
        .put("contextBodies", p.contextBodies())
        .put("generatedAt", p.generatedAt().toString())
        .put("testotterVersion", p.testotterVersion());
    entry
        .review()
        .ifPresentOrElse(
            review ->
                node.putObject("review")
                    .put("verdict", review.verdict().json())
                    .put("clauseHash", review.clauseHash())
                    .put("testHash", review.testHash())
                    .put("reason", review.reason()),
            () -> node.putNull("review"));
    return node;
  }

  static LockFile read(final String file, final String text) {
    final JsonNode root;
    try {
      root = StableJson.MAPPER.readTree(text);
    } catch (JacksonException e) {
      throw LockErrors.malformed(file, "not valid JSON: " + e.getOriginalMessage(), e);
    }
    if (!root.isObject()) {
      throw LockErrors.malformed(file, "expected a JSON object", null);
    }
    final JsonNode format = root.get(FORMAT_KEY);
    if (format == null || !format.isInt() || format.asInt() != LockFile.FORMAT) {
      throw new TestotterException(
          LockErrors.SCHEMA_MISMATCH,
          file + " has lock format " + format + ", expected " + LockFile.FORMAT,
          "run testotterGenerate --relock (Phase 2), or delete the lock file and regenerate the"
              + " spec's tests");
    }
    final JsonFields fields = new JsonFields(file, root, "");
    final JsonFields clauses = fields.object("clauses");
    final Map<ClauseId, LockEntry> entries = new LinkedHashMap<>();
    for (final Map.Entry<String, JsonNode> clause : clauses.node().properties()) {
      final ClauseId id = clauseId(clauses, clause.getKey());
      entries.put(id, entry(clauses.object(clause.getKey())));
    }
    return LockFile.of(
        fields.string("spec"), fields.string("testClass"), fields.string("fixtureHash"), entries);
  }

  private static LockEntry entry(final JsonFields entry) {
    final JsonFields p = entry.object("provenance");
    final Provenance provenance =
        new Provenance(
            p.string("agent"),
            p.string("model"),
            p.string("templateId"),
            p.string("steeringHash"),
            p.string("subjectHash"),
            p.string("supportHash"),
            p.bool("contextBodies"),
            instant(p, "generatedAt"),
            p.string("testotterVersion"));
    return new LockEntry(
        entry.string("clauseHash"),
        entry.string("inputsHash"),
        entry.string("test"),
        entry.string("testHash"),
        entry.list("assertedThenSteps", node -> node.isInt() ? node.asInt() : null, "integers"),
        entry.list(
            "previousIds",
            node ->
                node.isString() && ClauseId.isValid(node.asString())
                    ? new ClauseId(node.asString())
                    : null,
            "clause IDs"),
        provenance,
        review(entry));
  }

  private static Optional<Review> review(final JsonFields entry) {
    if (entry.required("review").isNull()) {
      return Optional.empty();
    }
    final JsonFields review = entry.object("review");
    final String verdict = review.string("verdict");
    for (final Review.Verdict value : Review.Verdict.values()) {
      if (value.json().equals(verdict)) {
        return Optional.of(
            new Review(
                value,
                review.string("clauseHash"),
                review.string("testHash"),
                review.string("reason")));
      }
    }
    throw review.problem(
        "'" + review.where("verdict") + "' must be consistent, inconsistent or unsure");
  }

  private static ClauseId clauseId(final JsonFields clauses, final String key) {
    if (!ClauseId.isValid(key)) {
      throw clauses.problem("'" + clauses.where(key) + "' is not a clause ID");
    }
    return new ClauseId(key);
  }

  private static Instant instant(final JsonFields fields, final String name) {
    final String text = fields.string(name);
    try {
      return Instant.parse(text);
    } catch (DateTimeParseException e) {
      throw fields.problem("'" + fields.where(name) + "' must be an ISO-8601 instant: " + text, e);
    }
  }
}
