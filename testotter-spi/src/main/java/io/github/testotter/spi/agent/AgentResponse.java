package io.github.testotter.spi.agent;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

/**
 * Response of an agent call (LLD §14).
 *
 * @param rawText the raw response text
 * @param outputFile the file written by a CLI agent
 * @param usage the token usage and cost
 * @param modelId the model that answered
 */
public record AgentResponse(
    String rawText, Optional<Path> outputFile, Usage usage, String modelId) {
  /** Rejects missing components and copies the collections. */
  public AgentResponse {
    Objects.requireNonNull(rawText, "rawText");
    Objects.requireNonNull(outputFile, "outputFile");
    Objects.requireNonNull(usage, "usage");
    Objects.requireNonNull(modelId, "modelId");
  }
}
