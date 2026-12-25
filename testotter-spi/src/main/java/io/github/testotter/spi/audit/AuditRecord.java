package io.github.testotter.spi.audit;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * One agent call, as recorded by {@link AuditSink}s (LLD §28.2).
 *
 * @param timestamp when the call was made
 * @param testotterVersion the Testotter version
 * @param operation {@code generate}, {@code review} or {@code import}
 * @param user the OS user or CI identity
 * @param projectId the project
 * @param clauseIds the target clauses
 * @param adapterId the adapter ID
 * @param modelId the model ID
 * @param contextFiles the files in the context, repository-relative
 * @param redactions the number of redactions applied
 * @param inputTokens input tokens
 * @param outputTokens output tokens
 * @param costUsd cost in US dollars
 * @param outcome {@code accepted}, {@code retry}, {@code ambiguous}, {@code failed} or {@code
 *     denied}
 * @param denialReason the policy denial reason, if denied
 */
public record AuditRecord(
    Instant timestamp,
    String testotterVersion,
    String operation,
    String user,
    String projectId,
    List<String> clauseIds,
    String adapterId,
    String modelId,
    List<String> contextFiles,
    int redactions,
    long inputTokens,
    long outputTokens,
    BigDecimal costUsd,
    String outcome,
    Optional<String> denialReason) {

  /** Rejects missing components and copies the lists. */
  public AuditRecord {
    Objects.requireNonNull(timestamp, "timestamp");
    Objects.requireNonNull(testotterVersion, "testotterVersion");
    Objects.requireNonNull(operation, "operation");
    Objects.requireNonNull(user, "user");
    Objects.requireNonNull(projectId, "projectId");
    clauseIds = List.copyOf(clauseIds);
    Objects.requireNonNull(adapterId, "adapterId");
    Objects.requireNonNull(modelId, "modelId");
    contextFiles = List.copyOf(contextFiles);
    Objects.requireNonNull(costUsd, "costUsd");
    Objects.requireNonNull(outcome, "outcome");
    Objects.requireNonNull(denialReason, "denialReason");
  }
}
