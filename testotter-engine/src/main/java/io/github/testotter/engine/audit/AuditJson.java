package io.github.testotter.engine.audit;

import io.github.testotter.spi.audit.AuditRecord;
import tools.jackson.core.StreamWriteFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Renders an audit record as one line of JSON (LLD §28.2). */
final class AuditJson {

  /** Compact output, so a record never spans lines; costs are written without exponent. */
  private static final JsonMapper JSON =
      JsonMapper.builder().enable(StreamWriteFeature.WRITE_BIGDECIMAL_AS_PLAIN).build();

  private AuditJson() {}

  /** One JSON object with the record's components in order; no line break. */
  static String toJson(final AuditRecord record) {
    final ObjectNode root = JSON.createObjectNode();
    root.put("timestamp", record.timestamp().toString());
    root.put("testotterVersion", record.testotterVersion());
    root.put("operation", record.operation());
    root.put("user", record.user());
    root.put("projectId", record.projectId());
    final ArrayNode clauses = root.putArray("clauseIds");
    record.clauseIds().forEach(clauses::add);
    root.put("adapterId", record.adapterId());
    root.put("modelId", record.modelId());
    final ArrayNode files = root.putArray("contextFiles");
    record.contextFiles().forEach(files::add);
    root.put("redactions", record.redactions());
    root.put("inputTokens", record.inputTokens());
    root.put("outputTokens", record.outputTokens());
    root.put("costUsd", record.costUsd());
    root.put("outcome", record.outcome());
    record.denialReason().ifPresent(reason -> root.put("denialReason", reason));
    return JSON.writeValueAsString(root);
  }
}
