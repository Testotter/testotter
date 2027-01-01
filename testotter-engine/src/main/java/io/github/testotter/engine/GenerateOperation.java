package io.github.testotter.engine;

import io.github.testotter.core.project.ProjectSnapshot;
import io.github.testotter.core.verify.CurrentSpec;
import io.github.testotter.engine.credentials.CredentialChain;
import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.context.ContextPolicy;
import io.github.testotter.spi.credentials.CredentialProvider;
import io.github.testotter.spi.generate.GenerateRequest;
import io.github.testotter.spi.generate.GenerationEnvironment;
import io.github.testotter.spi.generate.GenerationService;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.report.ReportKind;
import java.util.HashMap;
import java.util.Map;

/**
 * The {@code generate} operation (LLD §25.2): the generation service with the engine's plumbing.
 */
final class GenerateOperation {

  private GenerateOperation() {}

  static GenerateResult run(final EngineContext context, final GenerateOptions options) {
    context.check("generate");
    final GenerationService service =
        context.env().generationService().orElseThrow(EngineErrors::noGeneration);
    checkTestClasses(context.snapshot(), context);
    final io.github.testotter.spi.generate.GenerateResult result =
        service.generate(
            new GenerateRequest(
                options.specs(),
                options.clauses(),
                options.force(),
                options.tdd(),
                options.strict(),
                options.dryRun(),
                options.debugPrompts()),
            environment(context));
    final String json = result.report().json();
    context.publish(ReportKind.GENERATE, json);
    return new GenerateResult(result.clauses(), result.usage(), options.strict(), json);
  }

  /**
   * Fails before any agent call if two specs would write the same managed class, or two clauses of
   * a spec would get the same test method name.
   */
  private static void checkTestClasses(
      final ProjectSnapshot snapshot, final EngineContext context) {
    final Map<String, String> owners = new HashMap<>();
    for (final CurrentSpec spec : snapshot.specs()) {
      final String path = EngineContext.slashes(spec.spec().path());
      final String testClass =
          context.adapter().planFile(spec.spec(), context.filePlans()).className();
      final String owner = owners.putIfAbsent(testClass, path);
      if (owner != null) {
        throw EngineErrors.sharedTestClass(testClass, owner, path);
      }
      checkTestMethods(path, context.adapter().testMethodNames(spec.spec()));
    }
  }

  private static void checkTestMethods(final String path, final Map<ClauseId, String> names) {
    final Map<String, ClauseId> owners = new HashMap<>();
    names.forEach((clause, method) -> {
      final ClauseId owner = owners.putIfAbsent(method, clause);
      if (owner != null) {
        throw EngineErrors.sharedTestMethod(path, owner.value(), clause.value(), method);
      }
    });
  }

  private static GenerationEnvironment environment(final EngineContext context) {
    final EngineServices services = context.services();
    final EngineEnvironment env = context.env();
    return new GenerationEnvironment(
        context.layout(),
        context.config().effective().view(),
        context.adapter(),
        services.extensions(AgentAdapterFactory.class),
        new CredentialChain(services.extensions(CredentialProvider.class)),
        services.extensions(ContextPolicy.class),
        services.extensions(GuardrailRule.class),
        context.steeringSources(),
        services.gate(),
        env.clock(),
        env.outputDir(),
        TestotterVersion.current(),
        env.warnings());
  }
}
