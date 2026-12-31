package io.github.testotter.generate.orchestrate;

import io.github.testotter.core.project.ProjectSnapshot;
import io.github.testotter.core.steering.SteeringResolver;
import io.github.testotter.generate.context.ContextResult;
import io.github.testotter.generate.context.GenerationContext;
import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.generate.plan.PlannedClause;
import io.github.testotter.spi.agent.AgentKind;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import io.github.testotter.spi.generate.GenerateRequest;
import io.github.testotter.spi.lang.GeneratedFilePlan;
import io.github.testotter.spi.lang.LanguageAdapter;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;

/**
 * Runs the units of one plan in order (LLD §10.5): refusals (dry run, a managed class of another
 * name, a spent budget), the clause limit, the context, then the validation loop.
 */
final class UnitRunner {

  private final GenerateRequest request;
  private final GenerationSettings settings;
  private final ProjectSnapshot snapshot;
  private final LanguageAdapter language;
  private final BudgetTracker budget;
  private final UnitTools tools;
  private final UnitFrames frames;
  private final ValidationLoop loop;
  private final LongSupplier ticker;

  UnitRunner(
      final GenerateRequest request,
      final GenerationSettings settings,
      final ProjectSnapshot snapshot,
      final BudgetTracker budget,
      final UnitTools tools,
      final ValidationLoop loop,
      final LongSupplier ticker) {
    this.request = request;
    this.settings = settings;
    this.snapshot = snapshot;
    this.language = tools.language();
    this.budget = budget;
    this.tools = tools;
    this.frames = tools.frames();
    this.loop = loop;
    this.ticker = ticker;
  }

  /** Runs a unit; the targets it cannot take are added to {@code skipped}. */
  UnitOutcome run(final GenerationUnit planned, final List<ClauseResult> skipped) {
    final GeneratedFilePlan file = language.planFile(planned.spec(), settings.filePlans());
    final Optional<String> refusal =
        request.dryRun() ? Optional.of("dry run") : mismatch(planned, file.className());
    if (refusal.isPresent()) {
      if (request.dryRun() && request.debugPrompts() && planned.needsAgent()) {
        dryRunPrompt(planned, file);
      }
      return ended(cut(planned, 0), results(planned, planned.targets(), refusal.get()));
    }
    final Prepared prepared = tools.preparation().prepare(planned, frames.file(planned, file));
    final GenerationUnit pending = prepared.unit();
    if (!pending.needsAgent()) {
      return UnitOutcome.withoutAgent(prepared, List.of(), List.of(), Timings.ZERO);
    }
    final Optional<String> stopped = budget.stopped();
    if (stopped.isPresent()) {
      return UnitOutcome.withoutAgent(
          prepared.withUnit(cut(pending, 0)),
          results(pending, pending.targets(), stopped.get()),
          List.of(),
          Timings.ZERO);
    }
    final int granted = budget.takeClauses(pending.targets().size());
    final GenerationUnit unit = cut(pending, granted);
    skipped.addAll(
        results(
            pending,
            pending.targets().subList(granted, pending.targets().size()),
            budget.clauseRefusal()));
    if (granted == 0) {
      return UnitOutcome.withoutAgent(prepared.withUnit(unit), List.of(), List.of(), Timings.ZERO);
    }
    final PhaseClock clock = new PhaseClock(ticker);
    final long start = clock.start();
    final ContextResult context = context(unit);
    clock.stop(PhaseClock.Phase.CONTEXT, start);
    if (context instanceof ContextResult.Blocked blocked) {
      return UnitOutcome.withoutAgent(
          prepared.withUnit(unit),
          blocked.results(unit),
          List.of(blocked.reason()),
          clock.timings());
    }
    final GenerationContext built = ((ContextResult.Built) context).context();
    return loop.run(
        frames.frame(
            prepared.withUnit(unit), file, built, language.promptTemplate(unit.spec().level())),
        built,
        clock);
  }

  private ContextResult context(final GenerationUnit unit) {
    return tools
        .builder()
        .build(unit, SteeringResolver.resolve(snapshot.steering(), unit.spec()), settings.budget());
  }

  /** Writes the first prompt of a unit in a dry run, rendered for a model agent. */
  private void dryRunPrompt(final GenerationUnit unit, final GeneratedFilePlan file) {
    if (context(unit) instanceof ContextResult.Built built) {
      final Prepared none =
          new Prepared(unit, Optional.empty(), Optional.empty(), List.of(), List.of());
      tools
          .dump()
          .prompt(
              unit.specPath(),
              1,
              tools
                  .prompts()
                  .render(
                      frames.frame(
                          none,
                          file,
                          built.context(),
                          language.promptTemplate(unit.spec().level())),
                      built.context(),
                      List.of(),
                      AgentKind.MODEL));
    }
  }

  /** The reason the existing managed class cannot take the planned class, if it cannot. */
  private Optional<String> mismatch(final GenerationUnit unit, final String testClass) {
    return unit.existingClass()
        .flatMap(file ->
            snapshot.discovery().tests().stream()
                .filter(test -> test.file().equals(file))
                .map(test -> topLevel(test.id()))
                .findFirst())
        .filter(existing -> !existing.equals(testClass))
        .map(existing ->
            "the managed class "
                + existing
                + " does not match the planned test class "
                + testClass
                + "; rename the class or change testClass in the spec");
  }

  private static UnitOutcome ended(final GenerationUnit unit, final List<ClauseResult> results) {
    return new UnitOutcome(
        unit,
        results,
        Optional.empty(),
        List.of(),
        List.of(),
        0,
        Usage.ZERO,
        Timings.ZERO,
        Optional.empty(),
        List.of());
  }

  private static List<ClauseResult> results(
      final GenerationUnit unit, final List<PlannedClause> targets, final String reason) {
    return targets.stream()
        .map(target ->
            new ClauseResult(
                unit.specPath(), target.clause().id(), ClauseStatus.SKIPPED, Optional.of(reason)))
        .toList();
  }

  /** The unit with only its first {@code targets} targets. */
  private static GenerationUnit cut(final GenerationUnit unit, final int targets) {
    return new GenerationUnit(
        unit.specPath(),
        unit.spec(),
        unit.targets().subList(0, targets),
        unit.removals(),
        unit.renames(),
        unit.existingClass());
  }

  private static String topLevel(final String testId) {
    final String type = testId.substring(0, testId.indexOf('#'));
    final int nested = type.indexOf('$');
    return nested < 0 ? type : type.substring(0, nested);
  }
}
