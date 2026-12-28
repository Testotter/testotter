package io.github.testotter.engine;

import io.github.testotter.core.project.ProjectSnapshot;
import io.github.testotter.engine.config.EffectiveConfig;
import io.github.testotter.engine.config.TestotterConfig;

/**
 * The Testotter engine (LLD §25): every front end runs its operations through this class. The
 * deterministic operations read the project when they run, check the configuration with the policy
 * enforcers first, and publish their report through the report sinks.
 */
public final class TestotterEngine implements AutoCloseable {

  private final EngineContext context;

  private TestotterEngine(final EngineContext context) {
    this.context = context;
  }

  /**
   * Creates an engine: discovers, checks and initialises the extensions (LLD §24).
   *
   * @param config the configuration
   * @param env what the front end supplies
   * @return the engine
   * @throws io.github.testotter.model.TestotterException {@code TOE-611} to {@code TOE-614} for
   *     extension problems, {@code TOE-701} if no adapter has the configured language
   */
  public static TestotterEngine create(final TestotterConfig config, final EngineEnvironment env) {
    final EngineServices services = EngineServices.create(config, env);
    return new TestotterEngine(
        new EngineContext(
            config,
            env,
            env.layout().orElseGet(() -> EngineServices.layout(config, env)),
            services.language(config.language()),
            services));
  }

  /**
   * Lints the specs (LLD §6), optionally applying the auto-fixes first.
   *
   * @param options the options
   * @return the findings
   */
  public LintResult lint(final LintOptions options) {
    return LintOperation.run(context, options);
  }

  /**
   * Verifies specs, locks and tests (LLD §12).
   *
   * @param options the options
   * @return the judged verdicts
   */
  public VerifyResult verify(final VerifyOptions options) {
    return VerifyOperation.run(context);
  }

  /**
   * Computes clause coverage (LLD §13) from a fresh verification and the test reports.
   *
   * @param options the test report directories
   * @return the coverage and the breached thresholds
   */
  public CoverageResult coverage(final CoverageOptions options) {
    return CoverageOperation.run(context, options);
  }

  /**
   * Writes the orphan baseline (LLD §11.2): every hand-written test that is not exempt.
   *
   * @param options the options
   * @return the baseline and how it changed
   */
  public BaselineResult baseline(final BaselineOptions options) {
    return BaselineOperation.run(context);
  }

  /**
   * Locks hand-written managed tests (LLD §11.1, §16.4) and migrates renamed clauses (§12.5). Every
   * target clause needs exactly one managed test; otherwise nothing is written.
   *
   * @param options the spec and optional clause
   * @return the locked or refused clauses
   * @throws io.github.testotter.model.TestotterException {@code TOE-702} if the spec or clause does
   *     not exist or the spec cannot be parsed
   */
  public LockResult lock(final LockOptions options) {
    context.check("lock");
    final ProjectSnapshot snapshot = context.snapshot();
    return new ManualLock(
            snapshot,
            context.verify(snapshot).clauses(),
            context.env().clock().instant(),
            TestotterVersion.current(),
            context.adapter(),
            context::snapshot)
        .lock(context.projectDir(), options);
  }

  /**
   * Generates managed tests with the generation service of the environment (LLD §10, §25.3).
   *
   * @param options what to generate
   * @return the result of every planned clause and {@code report.json}
   * @throws io.github.testotter.model.TestotterException {@code TOE-401} if a policy denies the
   *     configuration or an agent call; {@code TOE-905} if the environment has no generation
   *     service; {@code TOE-906} if two specs generate the same test class; the errors of the
   *     generation service
   */
  public GenerateResult generate(final GenerateOptions options) {
    return GenerateOperation.run(context, options);
  }

  /**
   * Lists the clauses whose inputs changed, by cause (LLD §16.4, Phase 1).
   *
   * @param options the options
   * @return the {@code INPUTS_CHANGED} clauses
   */
  public ImpactResult impact(final ImpactOptions options) {
    context.check("impact");
    final ProjectSnapshot snapshot = context.snapshot();
    return ImpactAnalysis.analyse(snapshot, context.verify(snapshot).clauses());
  }

  /**
   * Returns the effective configuration with the source of every value (LLD §26).
   *
   * @return the effective configuration
   */
  public EffectiveConfig effectiveConfig() {
    context.check("config");
    return context.config().effective();
  }

  /** Releases nothing: the front end that created the generation class loader closes it (§25.3). */
  @Override
  public void close() {
    // The engine holds no resources.
  }
}
