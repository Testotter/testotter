package io.github.testotter.generate.orchestrate;

import io.github.testotter.core.guardrail.GuardrailRunner;
import io.github.testotter.core.project.ProjectSnapshot;
import io.github.testotter.generate.context.ContextBuilder;
import io.github.testotter.generate.context.ContextPolicyChain;
import io.github.testotter.generate.context.DefaultContextPolicy;
import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.generate.plan.Plan;
import io.github.testotter.generate.plan.PlanInput;
import io.github.testotter.generate.plan.Planner;
import io.github.testotter.generate.prompt.PromptRenderer;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.GenerateRequest;
import io.github.testotter.spi.generate.GenerationEnvironment;
import io.github.testotter.spi.lang.LanguageAdapter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Runs the validation loop over every unit of a plan (LLD §10.5, §10.8): reads the project, plans,
 * applies each unit's deterministic edits, builds its context and lets the agent generate its class
 * until the merged class validates, within the budget. The caller writes each outcome (§10.6).
 */
public final class Orchestrator {

  private final GenerationEnvironment env;
  private final LongSupplier ticker;
  private final StrengthCheck strength;

  /**
   * Creates the orchestrator.
   *
   * @param env the project, configuration and extensions
   */
  public Orchestrator(final GenerationEnvironment env) {
    this(env, System::nanoTime, StrengthCheck.NONE);
  }

  Orchestrator(
      final GenerationEnvironment env, final LongSupplier ticker, final StrengthCheck strength) {
    this.env = env;
    this.ticker = ticker;
    this.strength = strength;
  }

  /**
   * Reads the project as it is now (LLD §25.2).
   *
   * @param settings the run's settings
   * @return the snapshot
   */
  public ProjectSnapshot snapshot(final GenerationSettings settings) {
    return ProjectSnapshot.load(
        new ProjectSnapshot.ProjectInputs(
            env.layout(),
            settings.specRoots(),
            env.steeringSources(),
            env.language(),
            settings.pendingEnabled()));
  }

  /**
   * Plans the request on a snapshot (LLD §10.1).
   *
   * @param request the request
   * @param settings the run's settings
   * @param snapshot the project
   * @return the plan
   */
  public Plan plan(
      final GenerateRequest request,
      final GenerationSettings settings,
      final ProjectSnapshot snapshot) {
    return Planner.plan(
        new PlanInput(
            snapshot.verifyInput(
                env.layout().projectDir(), Optional.empty(), List.of(), settings.pendingEnabled()),
            request.specs(),
            request.clauses(),
            request.force(),
            request.tdd()));
  }

  /**
   * Runs the validation loop for every unit of the plan.
   *
   * @param request the request ({@code dryRun} makes no agent call)
   * @param settings the run's settings
   * @param snapshot the project the plan was made on
   * @param plan the plan
   * @param done called with each unit's outcome right after the unit, so that it is written before
   *     the next unit runs
   * @return the outcome per unit
   * @throws io.github.testotter.model.TestotterException {@code TOE-401} if a policy denies a call;
   *     {@code TOE-904} if no agent adapter can run; the language adapter's compile and run errors
   */
  public OrchestrationResult run(
      final GenerateRequest request,
      final GenerationSettings settings,
      final ProjectSnapshot snapshot,
      final Plan plan,
      final Consumer<UnitOutcome> done) {
    final List<ClauseResult> skipped = new ArrayList<>(plan.skipped());
    final List<UnitOutcome> outcomes = new ArrayList<>();
    final BudgetTracker budget = new BudgetTracker(settings.budget());
    final ContextPolicyChain chain =
        new ContextPolicyChain(DefaultContextPolicy.of(env.config()), env.contextPolicies());
    final LanguageAdapter language = env.language();
    try (AgentSession session =
        new AgentSession(env, settings, new WorkDir(env.layout().projectDir(), env.outputDir()))) {
      final Prompts prompts = new Prompts(new PromptRenderer(chain), session, settings);
      final PromptDump dump = new PromptDump(request.debugPrompts(), env.outputDir());
      final UnitRunner units =
          new UnitRunner(
              request,
              settings,
              snapshot,
              budget,
              new UnitTools(
                  language,
                  new ContextBuilder(language, env.layout(), chain),
                  new UnitFrames(
                      env.layout(), snapshot.steering(), settings.pendingEnabled(), language),
                  new Preparation(language, env.layout(), snapshot, settings),
                  prompts,
                  dump),
              new ValidationLoop(
                  prompts,
                  session,
                  budget,
                  new AttemptValidator(
                      language,
                      env.layout(),
                      GuardrailRunner.create(
                          language.guardrailRules(),
                          env.guardrails(),
                          settings.maxTimeoutSeconds()),
                      settings,
                      strength),
                  settings,
                  dump),
              ticker);
      for (final GenerationUnit unit : plan.units()) {
        final UnitOutcome outcome = units.run(unit, skipped);
        done.accept(outcome);
        outcomes.add(outcome);
      }
    }
    return new OrchestrationResult(outcomes, skipped, budget.spent());
  }
}
