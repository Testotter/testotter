package io.github.testotter.generate.orchestrate;

import io.github.testotter.core.project.ProjectSnapshot;
import io.github.testotter.core.steering.SteeringResolver;
import io.github.testotter.generate.context.ContextBuilder;
import io.github.testotter.generate.context.ContextResult;
import io.github.testotter.generate.context.GenerationContext;
import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.generate.plan.PlannedClause;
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
  private final ContextBuilder builder;
  private final UnitFrames frames;
  private final ValidationLoop loop;
  private final LongSupplier ticker;

  UnitRunner(
      final GenerateRequest request,
      final GenerationSettings settings,
      final ProjectSnapshot snapshot,
      final LanguageAdapter language,
      final BudgetTracker budget,
      final ContextBuilder builder,
      final UnitFrames frames,
      final ValidationLoop loop,
      final LongSupplier ticker) {
    this.request = request;
    this.settings = settings;
    this.snapshot = snapshot;
    this.language = language;
    this.budget = budget;
    this.builder = builder;
    this.frames = frames;
    this.loop = loop;
    this.ticker = ticker;
  }

  /** Runs a unit; the targets it cannot take are added to {@code skipped}. */
  UnitOutcome run(final GenerationUnit planned, final List<ClauseResult> skipped) {
    if (!planned.needsAgent()) {
      return UnitOutcome.withoutAgent(planned);
    }
    final GeneratedFilePlan file = language.planFile(planned.spec());
    final Optional<String> refusal =
        request.dryRun()
            ? Optional.of("dry run")
            : mismatch(planned, file.className()).or(budget::stopped);
    if (refusal.isPresent()) {
      return ended(cut(planned, 0), results(planned, planned.targets(), refusal.get()));
    }
    final int granted = budget.takeClauses(planned.targets().size());
    final GenerationUnit unit = cut(planned, granted);
    skipped.addAll(
        results(
            planned,
            planned.targets().subList(granted, planned.targets().size()),
            budget.clauseRefusal()));
    if (granted == 0) {
      return UnitOutcome.withoutAgent(unit);
    }
    final PhaseClock clock = new PhaseClock(ticker);
    final long start = clock.start();
    final ContextResult context =
        builder.build(
            unit, SteeringResolver.resolve(snapshot.steering(), unit.spec()), settings.budget());
    clock.stop(PhaseClock.Phase.CONTEXT, start);
    if (context instanceof ContextResult.Blocked blocked) {
      return new UnitOutcome(
          unit,
          blocked.results(unit),
          Optional.empty(),
          List.of(),
          List.of(blocked.reason()),
          0,
          Usage.ZERO,
          clock.timings());
    }
    final GenerationContext built = ((ContextResult.Built) context).context();
    return loop.run(
        frames.frame(unit, file, built, language.promptTemplate(unit.spec().level())),
        built,
        clock);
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
        unit, results, Optional.empty(), List.of(), List.of(), 0, Usage.ZERO, Timings.ZERO);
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
