package io.github.testotter.generate.orchestrate;

import io.github.testotter.generate.context.GenerationContext;
import io.github.testotter.generate.prompt.PromptOptions;
import io.github.testotter.generate.prompt.PromptRenderer;
import io.github.testotter.generate.prompt.RenderedPrompt;
import io.github.testotter.spi.agent.AgentKind;
import java.util.List;
import java.util.Optional;

/**
 * Renders the prompt of an attempt (LLD §10.3): a CLI agent is told to write {@link
 * WorkDir#ANSWER_FILE}, a model agent to reply with the JSON object.
 */
final class Prompts {

  private final PromptRenderer renderer;
  private final AgentSession session;
  private final GenerationSettings settings;

  Prompts(
      final PromptRenderer renderer,
      final AgentSession session,
      final GenerationSettings settings) {
    this.renderer = renderer;
    this.session = session;
    this.settings = settings;
  }

  RenderedPrompt render(
      final UnitFrame frame, final GenerationContext context, final List<String> feedback) {
    return render(frame, context, feedback, session.kind());
  }

  /** Renders for an agent kind, without creating the agent (a dry run's model prompt). */
  RenderedPrompt render(
      final UnitFrame frame,
      final GenerationContext context,
      final List<String> feedback,
      final AgentKind kind) {
    return renderer.render(
        frame.template(),
        context,
        new PromptOptions(
            frame.testClass(),
            kind,
            kind == AgentKind.CLI_AGENT ? Optional.of(WorkDir.ANSWER_FILE) : Optional.empty(),
            settings.maxTimeoutSeconds(),
            feedback,
            frame.methodNames()));
  }
}
