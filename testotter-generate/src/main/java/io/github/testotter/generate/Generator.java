package io.github.testotter.generate;

import io.github.testotter.core.lock.LockStore;
import io.github.testotter.core.project.ProjectSnapshot;
import io.github.testotter.generate.orchestrate.GenerationSettings;
import io.github.testotter.generate.orchestrate.OrchestrationResult;
import io.github.testotter.generate.orchestrate.Orchestrator;
import io.github.testotter.generate.orchestrate.UnitOutcome;
import io.github.testotter.generate.plan.Plan;
import io.github.testotter.generate.write.GenerateReport;
import io.github.testotter.generate.write.LockUpdate;
import io.github.testotter.generate.write.ManagedFiles;
import io.github.testotter.generate.write.Renames;
import io.github.testotter.generate.write.ReportWriter;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.GenerateRequest;
import io.github.testotter.spi.generate.GenerateResult;
import io.github.testotter.spi.generate.GenerationEnvironment;
import io.github.testotter.spi.report.ReportDocument;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * One generation run (LLD §10): migrate renames, plan, run the validation loop over every unit and
 * write each unit's class and lock entries right after it, then the report (§10.6, §10.7). A dry
 * run writes only the report.
 */
public final class Generator {

  private final GenerationEnvironment env;
  private final Orchestrator orchestrator;

  /**
   * Creates the generator.
   *
   * @param env the project, configuration and extensions
   */
  public Generator(final GenerationEnvironment env) {
    this(env, new Orchestrator(env));
  }

  /**
   * Creates the generator with an orchestrator.
   *
   * @param env the project, configuration and extensions
   * @param orchestrator runs the units
   */
  public Generator(final GenerationEnvironment env, final Orchestrator orchestrator) {
    this.env = env;
    this.orchestrator = orchestrator;
  }

  /**
   * Runs a request.
   *
   * @param request what to generate
   * @return the result per clause, the usage and {@code report.json}
   * @throws io.github.testotter.model.TestotterException {@code TOE-401} if a policy denies an
   *     agent call (files written before stay); {@code TOE-904} if no agent adapter can run; {@code
   *     TOE-907} if the formatter cannot run; {@code TOE-908} if a file cannot be written
   */
  public GenerateResult generate(final GenerateRequest request) {
    final GenerationSettings settings = GenerationSettings.of(env.config());
    final Path projectDir = env.layout().projectDir();
    final LockStore locks = new LockStore(projectDir);
    ProjectSnapshot snapshot = orchestrator.snapshot(settings);
    Plan plan = orchestrator.plan(request, settings, snapshot);
    List<ClauseResult> renamed = List.of();
    if (!request.dryRun() && plan.units().stream().anyMatch(unit -> !unit.renames().isEmpty())) {
      renamed =
          new Renames(env.language(), locks)
              .migrate(plan, snapshot, () -> orchestrator.snapshot(settings));
      snapshot = orchestrator.snapshot(settings);
      plan = orchestrator.plan(request, settings, snapshot);
      final Set<String> planned =
          plan.units().stream()
              .flatMap(
                  unit -> unit.targets().stream().map(t -> unit.specPath() + "#" + t.clause().id()))
              .collect(Collectors.toSet());
      renamed =
          renamed.stream()
              .filter(result -> !planned.contains(result.specPath() + "#" + result.clause()))
              .toList();
    }
    final ManagedFiles files = new ManagedFiles(projectDir);
    final LockUpdate update = new LockUpdate(locks, env.clock().instant(), env.testotterVersion());
    final OrchestrationResult result =
        orchestrator.run(
            request,
            settings,
            snapshot,
            plan,
            outcome -> {
              if (!request.dryRun()) {
                write(outcome, files, update, settings);
              }
            });
    final GenerateReport report = GenerateReport.of(request.dryRun(), renamed, result);
    ReportWriter.writeMarkdown(env.outputDir(), report);
    return new GenerateResult(
        report.clauses(), result.usage(), new ReportDocument(ReportWriter.json(report)));
  }

  private void write(
      final UnitOutcome outcome,
      final ManagedFiles files,
      final LockUpdate update,
      final GenerationSettings settings) {
    if (outcome.write().isEmpty()) {
      return;
    }
    files.write(outcome.write().get());
    update.update(outcome, orchestrator.snapshot(settings));
  }
}
