package io.github.testotter.generate.prompt;

import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.agent.AgentKind;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * How a prompt is rendered for one agent call (LLD §10.3).
 *
 * @param testClass the fully qualified name of the test class to write
 * @param agentKind the kind of agent: a model answers with the JSON, a CLI agent writes it to a
 *     file
 * @param outputFile for a CLI agent, the file the JSON goes to, as the agent sees it (with {@code
 *     /}); empty for a model
 * @param maxTimeoutSeconds {@code generate.maxTimeoutSeconds} (G005)
 * @param feedback the problems of the previous attempt, empty on the first one (LLD §10.4)
 * @param methodNames the test method name of each target clause, from the language adapter; a
 *     clause without one lets the agent choose (LLD §10.3, T10.10)
 */
public record PromptOptions(
    String testClass,
    AgentKind agentKind,
    Optional<String> outputFile,
    int maxTimeoutSeconds,
    List<String> feedback,
    Map<ClauseId, String> methodNames) {
  /** Rejects missing components, a CLI agent without an output file, and copies the list. */
  public PromptOptions {
    Objects.requireNonNull(testClass, "testClass");
    Objects.requireNonNull(agentKind, "agentKind");
    Objects.requireNonNull(outputFile, "outputFile");
    if (agentKind == AgentKind.CLI_AGENT && outputFile.isEmpty()) {
      throw new IllegalArgumentException("a CLI agent needs an output file");
    }
    feedback = List.copyOf(feedback);
    methodNames = Map.copyOf(methodNames);
  }

  /**
   * Options without method names: the agent chooses them.
   *
   * @param testClass the fully qualified name of the test class to write
   * @param agentKind the kind of agent
   * @param outputFile for a CLI agent, the file the JSON goes to; empty for a model
   * @param maxTimeoutSeconds {@code generate.maxTimeoutSeconds} (G005)
   * @param feedback the problems of the previous attempt, empty on the first one
   */
  public PromptOptions(
      final String testClass,
      final AgentKind agentKind,
      final Optional<String> outputFile,
      final int maxTimeoutSeconds,
      final List<String> feedback) {
    this(testClass, agentKind, outputFile, maxTimeoutSeconds, feedback, Map.of());
  }
}
