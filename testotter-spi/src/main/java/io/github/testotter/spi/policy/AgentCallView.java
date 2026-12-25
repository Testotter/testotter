package io.github.testotter.spi.policy;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Read-only view of an agent call about to be made (LLD §28.1).
 *
 * @param operation the operation: {@code generate}, {@code review} or {@code import}
 * @param adapterId the adapter ID
 * @param modelId the model ID
 * @param settings the adapter settings
 * @param contextFiles the files in the context, repository-relative
 * @param promptChars the prompt size in characters
 */
public record AgentCallView(
    String operation,
    String adapterId,
    String modelId,
    Map<String, String> settings,
    List<String> contextFiles,
    long promptChars) {
  /** Rejects missing components and copies the collections. */
  public AgentCallView {
    Objects.requireNonNull(operation, "operation");
    Objects.requireNonNull(adapterId, "adapterId");
    Objects.requireNonNull(modelId, "modelId");
    settings = Map.copyOf(settings);
    contextFiles = List.copyOf(contextFiles);
  }
}
