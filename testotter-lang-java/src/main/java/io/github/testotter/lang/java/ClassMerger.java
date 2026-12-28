package io.github.testotter.lang.java;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.lang.MergeRequest;
import io.github.testotter.spi.lang.MergeResult;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Merges generated test methods into a managed test class (LLD §10.6). The edits splice text, so
 * every member that is kept keeps its text; the formatter then sorts the imports, removes unused
 * ones and formats the class, which leaves members that were already formatted byte-identical.
 */
final class ClassMerger {

  private final JavaFormatter formatter;
  private final TestHasher hasher = new TestHasher();

  ClassMerger(final JavaFormatter formatter) {
    this.formatter = formatter;
  }

  MergeResult merge(final MergeRequest request) {
    final Optional<ClassText> existing =
        request.existing().map(source -> ClassText.parse(request.file(), source));
    final Optional<ClassText> generated;
    try {
      generated = request.generated().map(source -> ClassText.parse(request.file(), source));
    } catch (TestotterException e) {
      return failed(List.of(e.getMessage()));
    }
    final List<String> problems = check(request, existing, generated);
    if (!problems.isEmpty()) {
      return failed(problems);
    }
    final boolean fixtureChanged =
        existing.isPresent()
            && generated.isPresent()
            && !hasher
                .fixture(existing.get().unit())
                .equals(hasher.fixture(generated.get().unit()));
    final Optional<ClassText> base = fixtureChanged ? generated : existing.or(() -> generated);
    final Map<ClauseId, ClauseMethod> chosen = choose(request, base, existing, generated);
    if (chosen.isEmpty()) {
      return new MergeResult(Optional.empty(), fixtureChanged, Map.of(), List.of());
    }
    final List<String> clashes = clashes(chosen);
    if (!clashes.isEmpty()) {
      return failed(clashes);
    }
    final JavaFormatter.Formatted formatted =
        formatter.format(Splicer.splice(request, base.orElseThrow(), existing, generated, chosen));
    if (formatted.problem().isPresent()) {
      return failed(
          List.of(
              "google-java-format cannot format the merged class: " + formatted.problem().get()));
    }
    final String source = formatted.source().orElseThrow();
    final ClassText merged = ClassText.parse(request.file(), source);
    final Map<ClauseId, String> tests = new LinkedHashMap<>();
    merged
        .clauseMethods()
        .forEach(
            (id, method) -> tests.put(id, merged.className() + "#" + method.getNameAsString()));
    return new MergeResult(Optional.of(source), fixtureChanged, tests, List.of());
  }

  private static List<String> check(
      final MergeRequest request,
      final Optional<ClassText> existing,
      final Optional<ClassText> generated) {
    final List<String> problems = new ArrayList<>();
    if (existing.isPresent() && generated.isPresent()) {
      final String managed = existing.get().className();
      final String written = generated.get().className();
      if (!managed.equals(written)) {
        problems.add("the class is " + written + "; keep the managed class " + managed);
      }
    }
    final Set<ClauseId> methods =
        generated.map(text -> text.clauseMethods().keySet()).orElse(Set.of());
    for (final ClauseId target : request.targets()) {
      if (!methods.contains(target)) {
        problems.add("the class has no test method with @TestotterClause(\"" + target + "\")");
      }
    }
    return problems;
  }

  /** The clause methods of the merged class and where each comes from, in their order. */
  private static Map<ClauseId, ClauseMethod> choose(
      final MergeRequest request,
      final Optional<ClassText> base,
      final Optional<ClassText> existing,
      final Optional<ClassText> generated) {
    final Map<ClauseId, ClauseMethod> chosen = new LinkedHashMap<>();
    final Set<ClauseId> targets = Set.copyOf(request.targets());
    if (base.equals(existing)) {
      existing.ifPresent(text ->
          text.clauseMethods().forEach((id, m) -> chosen.put(id, new ClauseMethod(text, m))));
      generated.ifPresent(text ->
          targets.forEach(
              id -> chosen.put(id, new ClauseMethod(text, text.clauseMethods().get(id)))));
    } else {
      final ClassText text = generated.orElseThrow();
      text.clauseMethods()
          .forEach((id, m) -> {
            if (targets.contains(id)) {
              chosen.put(id, new ClauseMethod(text, m));
            }
          });
      existing.ifPresent(old ->
          old.clauseMethods()
              .forEach((id, m) -> {
                if (!targets.contains(id)) {
                  chosen.putIfAbsent(id, new ClauseMethod(old, m));
                }
              }));
    }
    request.removals().forEach(chosen::remove);
    return chosen;
  }

  private static List<String> clashes(final Map<ClauseId, ClauseMethod> chosen) {
    final Map<String, ClauseId> names = new HashMap<>();
    final List<String> clashes = new ArrayList<>();
    chosen.forEach((id, choice) -> {
      final ClauseId other = names.putIfAbsent(choice.method().getNameAsString(), id);
      if (other != null) {
        clashes.add(
            "the test methods of "
                + other
                + " and "
                + id
                + " are both named "
                + choice.method().getNameAsString()
                + "; give each clause its own method name");
      }
    });
    return clashes;
  }

  private static MergeResult failed(final List<String> problems) {
    return new MergeResult(Optional.empty(), false, Map.of(), problems);
  }
}
