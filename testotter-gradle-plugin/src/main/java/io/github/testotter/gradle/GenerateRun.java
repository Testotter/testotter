package io.github.testotter.gradle;

import io.github.testotter.engine.GenerateOptions;
import io.github.testotter.engine.GenerateResult;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import io.github.testotter.spi.generate.GenerationService;
import io.github.testotter.spi.lang.ProjectLayout;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.ServiceLoader;
import java.util.function.Consumer;

/**
 * Runs {@code engine.generate} with the parameters of {@link GenerateWork} (LLD §16.5, §25.3). The
 * generation service is the first {@link GenerationService} on the plugin class path, which in the
 * worker holds {@code testotterGenerator}; the agent adapters and credential providers there are
 * built-in extensions. The output is that of {@code testotter generate} (§27.2).
 */
final class GenerateRun {

  /** Generation is not available. */
  static final String UNAVAILABLE = "TOE-905";

  private GenerateRun() {}

  /**
   * Generates and logs the result.
   *
   * @param parameters the parameters of the task
   * @param report receives the report
   * @param warnings receives the warnings of the engine
   * @throws TestotterVerificationException if the result failed ({@code --strict})
   * @throws org.gradle.api.GradleException with the code and hint of a Testotter error
   */
  static void run(
      final GenerateWork.Parameters parameters,
      final Consumer<String> report,
      final Consumer<String> warnings) {
    final Path projectDir = parameters.getProjectDir().get().getAsFile().toPath();
    final Path outputDir = parameters.getOutputDir().get().getAsFile().toPath();
    final List<Path> runtime = EngineRequest.paths(parameters.getTestRuntimeClasspath().getFiles());
    final EngineRequest request =
        new EngineRequest(
            projectDir,
            TestotterEngineTask.file(parameters.getConfigFile()),
            parameters.getOverrides().get(),
            List.copyOf(parameters.getSteeringPacks().getFiles()),
            List.copyOf(parameters.getExtensionJars().getFiles()),
            new ProjectLayout(
                projectDir,
                EngineRequest.paths(parameters.getMainSources().getFiles()),
                EngineRequest.paths(parameters.getSupportSources().getFiles()),
                EngineRequest.paths(parameters.getManagedTestSources().getFiles()),
                EngineRequest.paths(parameters.getHandWrittenTestSources().getFiles()),
                EngineRequest.paths(parameters.getCompileClasspath().getFiles()),
                runtime,
                EngineRequest.paths(parameters.getIntegrationCompileClasspath().getFiles()),
                EngineRequest.paths(parameters.getIntegrationRuntimeClasspath().getFiles()),
                outputDir.resolve("generate/classes")),
            outputDir,
            Clock.systemUTC(),
            warnings);
    final GenerateResult result =
        request.run(
            env ->
                env.withGenerationService(service(EngineClassLoaders.plugin()))
                    .withTestRuntimeClasspath(runtime),
            engine -> engine.generate(options(parameters)));
    final String text = text(result);
    if (result.failed()) {
      throw new TestotterVerificationException(text);
    }
    report.accept(text);
  }

  /** The first generation service of a class loader, the plugin's in the worker. */
  static GenerationService service(final ClassLoader loader) {
    return ServiceLoader.load(GenerationService.class, loader)
        .findFirst()
        .orElseThrow(() ->
            new TestotterException(
                UNAVAILABLE,
                "generation is not available: no generation service on the testotterGenerator"
                    + " class path",
                "the plugin adds testotter-generate to testotterGenerator; check that the"
                    + " configuration resolves from your repositories (Maven Central)"));
  }

  private static GenerateOptions options(final GenerateWork.Parameters parameters) {
    return new GenerateOptions(
        parameters.getSpecs().get(),
        parameters.getClauses().get().stream().map(ClauseId::new).toList(),
        parameters.getForce().get(),
        parameters.getTdd().get(),
        parameters.getStrict().get(),
        parameters.getPlan().get(),
        parameters.getDebugPrompts().get());
  }

  /** One line per clause, then the summary, like {@code testotter generate}. */
  static String text(final GenerateResult result) {
    final StringBuilder text = new StringBuilder(256);
    for (final ClauseResult clause : result.clauses()) {
      text.append(clause.status().name())
          .append(' ')
          .append(clause.specPath())
          .append(' ')
          .append(clause.clause().value());
      clause.detail().ifPresent(detail -> text.append(": ").append(detail));
      text.append('\n');
    }
    final Usage usage = result.usage();
    return text.append("Testotter generate: ")
        .append(result.count(ClauseStatus.ACCEPTED))
        .append(" accepted, ")
        .append(result.count(ClauseStatus.AMBIGUOUS))
        .append(" ambiguous, ")
        .append(result.count(ClauseStatus.FAILED))
        .append(" failed, ")
        .append(result.count(ClauseStatus.SKIPPED))
        .append(" skipped, ")
        .append(result.count(ClauseStatus.BLOCKED_BY_POLICY))
        .append(" blocked; ")
        .append(usage.inputTokens() + usage.outputTokens())
        .append(" tokens, $")
        .append(usage.costUsd().toPlainString())
        .toString();
  }
}
