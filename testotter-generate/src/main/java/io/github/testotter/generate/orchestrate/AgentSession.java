package io.github.testotter.generate.orchestrate;

import io.github.testotter.generate.GenerateErrors;
import io.github.testotter.generate.prompt.RenderedPrompt;
import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentKind;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.generate.AgentCallGate;
import io.github.testotter.spi.generate.AgentCallOutcome;
import io.github.testotter.spi.generate.GenerationEnvironment;
import io.github.testotter.spi.policy.AgentCallView;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The agent adapter of a run, created on first use and closed with the session. Every call is
 * checked by the {@link AgentCallGate} first (LLD §28); its record follows once the pipeline knows
 * the outcome.
 */
final class AgentSession implements AutoCloseable {

  /** The operation of generation calls in policy views and audit records. */
  static final String OPERATION = "generate";

  private final GenerationEnvironment environment;
  private final GenerationSettings settings;
  private final WorkDir workDir;
  private Optional<AgentAdapter> adapter = Optional.empty();

  AgentSession(
      final GenerationEnvironment environment,
      final GenerationSettings settings,
      final WorkDir workDir) {
    this.environment = environment;
    this.settings = settings;
    this.workDir = workDir;
  }

  /** The configured adapter ID; fails if none is configured. */
  String adapterId() {
    return settings
        .adapter()
        .orElseThrow(() -> GenerateErrors.noAgent("no agent is configured for generation"));
  }

  AgentKind kind() {
    return adapter().kind();
  }

  /** The policy view of a call with this session's adapter and settings. */
  AgentCallView view(final List<String> contextFiles, final long promptChars) {
    return new AgentCallView(
        OPERATION,
        adapterId(),
        settings.model(),
        settings.agentSettings(),
        contextFiles,
        promptChars);
  }

  /**
   * Checks the call with the gate and makes it in the agent's work directory (LLD §10.5). The
   * response's text is the answer: the output file's text if the agent wrote one. A failed call is
   * recorded as {@code failed}.
   *
   * @throws AgentException if the adapter fails or its output file cannot be read
   */
  AgentResponse call(
      final RenderedPrompt prompt,
      final AgentCallView view,
      final List<String> clauseIds,
      final int redactions,
      final Map<String, String> metadata,
      final int maxOutputTokens)
      throws AgentException {
    gate().check(view, clauseIds, redactions);
    final boolean cli = kind() == AgentKind.CLI_AGENT;
    final AgentRequest request =
        new AgentRequest(
            prompt.systemPrompt(),
            prompt.userPrompt(),
            cli ? workDir.prepare() : workDir.projectDir(),
            workDir.answer(),
            maxOutputTokens,
            GenerationSettings.AGENT_TIMEOUT,
            metadata);
    try {
      final AgentResponse response = adapter().generate(request);
      return new AgentResponse(
          answerText(response), response.outputFile(), response.usage(), response.modelId());
    } catch (AgentException e) {
      gate()
          .record(
              view, clauseIds, redactions, settings.model(), Usage.ZERO, AgentCallOutcome.FAILED);
      throw e;
    } finally {
      if (cli) {
        workDir.clean();
      }
    }
  }

  private static String answerText(final AgentResponse response) throws AgentException {
    if (response.outputFile().isEmpty()) {
      return response.rawText();
    }
    try {
      return Files.readString(response.outputFile().get(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new AgentException("cannot read the answer " + response.outputFile().get(), e);
    }
  }

  void record(
      final AgentCallView view,
      final List<String> clauseIds,
      final int redactions,
      final AgentResponse response,
      final AgentCallOutcome outcome) {
    gate().record(view, clauseIds, redactions, response.modelId(), response.usage(), outcome);
  }

  private AgentCallGate gate() {
    return environment.gate();
  }

  private AgentAdapter adapter() {
    if (adapter.isEmpty()) {
      final String id = adapterId();
      final AgentAdapterFactory factory =
          environment.agents().stream()
              .filter(candidate -> candidate.id().equals(id))
              .findFirst()
              .orElseThrow(() ->
                  GenerateErrors.noAgent(
                      "the agent adapter " + id + " is not on the generation class path"));
      adapter = Optional.of(factory.create(settings.agentSettings(), environment.credentials()));
    }
    return adapter.get();
  }

  @Override
  public void close() {
    adapter.ifPresent(AgentAdapter::close);
  }
}
