package io.github.testotter.spi.generate;

import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.context.ContextPolicy;
import io.github.testotter.spi.credentials.CredentialProvider;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.policy.EffectiveConfigView;
import io.github.testotter.spi.steering.SteeringSource;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Everything a generation operation needs from the engine (LLD §23.9, §25.3): the project, the
 * effective configuration and the enabled extensions, in order.
 *
 * @param layout the project layout
 * @param config the effective configuration
 * @param language the selected language adapter
 * @param agents the enabled agent adapter factories
 * @param credentials the credential provider chain
 * @param contextPolicies the extension context policies; the pipeline puts the built-in {@code
 *     default} policy first (LLD §10.2)
 * @param guardrails the extension guardrail rules (built-in rules come from the language adapter)
 * @param steeringSources the steering sources
 * @param gate policy and audit around every agent call
 * @param clock the clock for timestamps and pending dates
 * @param outputDir the output directory of reports, {@code build/testotter} in the project
 * @param testotterVersion the Testotter version, for lock provenance
 * @param warnings receives warnings for the user
 */
public record GenerationEnvironment(
    ProjectLayout layout,
    EffectiveConfigView config,
    LanguageAdapter language,
    List<AgentAdapterFactory> agents,
    CredentialProvider credentials,
    List<ContextPolicy> contextPolicies,
    List<GuardrailRule> guardrails,
    List<SteeringSource> steeringSources,
    AgentCallGate gate,
    Clock clock,
    Path outputDir,
    String testotterVersion,
    Consumer<String> warnings) {

  /** Rejects missing components and copies the lists. */
  public GenerationEnvironment {
    Objects.requireNonNull(layout, "layout");
    Objects.requireNonNull(config, "config");
    Objects.requireNonNull(language, "language");
    agents = List.copyOf(agents);
    Objects.requireNonNull(credentials, "credentials");
    contextPolicies = List.copyOf(contextPolicies);
    guardrails = List.copyOf(guardrails);
    steeringSources = List.copyOf(steeringSources);
    Objects.requireNonNull(gate, "gate");
    Objects.requireNonNull(clock, "clock");
    Objects.requireNonNull(outputDir, "outputDir");
    Objects.requireNonNull(testotterVersion, "testotterVersion");
    Objects.requireNonNull(warnings, "warnings");
  }
}
