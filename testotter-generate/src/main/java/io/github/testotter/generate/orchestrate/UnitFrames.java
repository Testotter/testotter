package io.github.testotter.generate.orchestrate;

import io.github.testotter.core.hash.InputsHash;
import io.github.testotter.core.steering.EffectiveSteering;
import io.github.testotter.core.steering.LoadedSteering;
import io.github.testotter.core.steering.SteeringResolver;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.generate.context.GenerationContext;
import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.generate.plan.PlannedClause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Pending;
import io.github.testotter.spi.lang.GeneratedFilePlan;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.PromptTemplate;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Builds the {@link UnitFrame} of a unit from the layout, the steering and its context. */
final class UnitFrames {

  private final ProjectLayout layout;
  private final LoadedSteering steering;
  private final boolean pendingEnabled;
  private final LanguageAdapter language;

  UnitFrames(
      final ProjectLayout layout,
      final LoadedSteering steering,
      final boolean pendingEnabled,
      final LanguageAdapter language) {
    this.layout = layout;
    this.steering = steering;
    this.pendingEnabled = pendingEnabled;
    this.language = language;
  }

  UnitFrame frame(
      final Prepared prepared,
      final GeneratedFilePlan file,
      final GenerationContext context,
      final PromptTemplate template) {
    final GenerationUnit unit = prepared.unit();
    final Path managedRoot = relative(layout.managedRoot(unit.spec().level()));
    final Map<ClauseId, EffectiveSteering> clauses = new LinkedHashMap<>();
    for (final PlannedClause target : unit.targets()) {
      clauses.put(
          target.clause().id(), SteeringResolver.resolve(steering, unit.spec(), target.clause()));
    }
    final Set<String> types = new LinkedHashSet<>();
    unit.spec().subject().ifPresent(types::add);
    final List<Path> roots = new ArrayList<>(layout.mainSources());
    roots.addAll(layout.supportSources());
    context.subject().files().forEach(path -> typeName(roots, path).ifPresent(types::add));
    context.support().files().forEach(path -> typeName(roots, path).ifPresent(types::add));
    types.addAll(context.subject().types());
    types.addAll(context.support().types());
    final Map<ClauseId, Pending> pending = new LinkedHashMap<>();
    unit.targets().stream()
        .filter(target -> target.state() == VerifyState.PENDING)
        .forEach(target ->
            target.pending().ifPresent(marker -> pending.put(target.clause().id(), marker)));
    final Set<ClauseId> red = new LinkedHashSet<>();
    if (pendingEnabled) {
      unit.spec().clauses().stream()
          .filter(clause -> InputsHash.effectivePending(unit.spec(), clause).isPresent())
          .forEach(clause -> red.add(clause.id()));
    }
    final Map<ClauseId, String> names = language.testMethodNames(unit.spec());
    final Map<ClauseId, String> methods = new LinkedHashMap<>();
    unit.targets().stream()
        .map(target -> target.clause().id())
        .filter(names::containsKey)
        .forEach(id -> methods.put(id, names.get(id)));
    final Path planned = managedRoot.resolve(file.path());
    return new UnitFrame(
        unit,
        file.className(),
        planned,
        managedRoot,
        clauses,
        types,
        template,
        file(unit, file),
        prepared,
        pending,
        red,
        methods);
  }

  /** Where a unit's class is written, relative to the project (LLD §10.6). */
  Path file(final GenerationUnit unit, final GeneratedFilePlan file) {
    return unit.existingClass()
        .map(this::relative)
        .orElseGet(() -> relative(layout.managedRoot(unit.spec().level())).resolve(file.path()));
  }

  /** The type a source file declares: its path below a source root, without the extension. */
  private Optional<String> typeName(final List<Path> roots, final Path file) {
    for (final Path root : roots) {
      final Path relativeRoot = relative(root);
      if (file.startsWith(relativeRoot) && !file.equals(relativeRoot)) {
        final String name = relativeRoot.relativize(file).toString().replace('\\', '/');
        final int dot = name.lastIndexOf('.');
        return Optional.of((dot > 0 ? name.substring(0, dot) : name).replace('/', '.'));
      }
    }
    return Optional.empty();
  }

  /** A path relative to the project directory. */
  Path relative(final Path path) {
    final Path dir = layout.projectDir().toAbsolutePath().normalize();
    return dir.relativize(dir.resolve(path).toAbsolutePath().normalize());
  }
}
