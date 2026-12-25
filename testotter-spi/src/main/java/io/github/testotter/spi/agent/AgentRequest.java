package io.github.testotter.spi.agent;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;

/**
 * One agent request (LLD §14).
 *
 * @param systemPrompt the system prompt
 * @param userPrompt the user prompt
 * @param workDir the working directory of CLI agents
 * @param expectedOutputFile the file a CLI agent must write
 * @param maxOutputTokens the output token limit
 * @param timeout the call timeout
 * @param metadata free-form metadata such as {@code clauseIds}
 */
public record AgentRequest(
    String systemPrompt,
    String userPrompt,
    Path workDir,
    Path expectedOutputFile,
    int maxOutputTokens,
    Duration timeout,
    Map<String, String> metadata) {

  /** Rejects missing components and copies the metadata. */
  public AgentRequest {
    Objects.requireNonNull(systemPrompt, "systemPrompt");
    Objects.requireNonNull(userPrompt, "userPrompt");
    Objects.requireNonNull(workDir, "workDir");
    Objects.requireNonNull(expectedOutputFile, "expectedOutputFile");
    Objects.requireNonNull(timeout, "timeout");
    metadata = Map.copyOf(metadata);
  }
}
