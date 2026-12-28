package io.github.testotter.core.steering;

import io.github.testotter.core.hash.Hashes;
import io.github.testotter.model.Clause;
import io.github.testotter.model.Level;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.guardrail.SteeringLint;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

/** Resolves the effective steering of a clause from the loaded layers (LLD §7.2). */
public final class SteeringResolver {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private SteeringResolver() {}

  /**
   * Resolves the effective steering of a clause.
   *
   * @param steering the rule sets of every layer
   * @param spec the clause's spec, for its level and {@code steering:} IDs
   * @param clause the clause, for its {@code > impl:} notes
   * @return the effective steering with its rendered markdown and hash
   */
  public static EffectiveSteering resolve(
      final LoadedSteering steering, final Spec spec, final Clause clause) {
    final List<RuleSet> sets = withOverrides(active(steering, spec));
    notes(spec, clause).ifPresent(sets::add);
    return effective(sets);
  }

  /**
   * Resolves the steering of a spec without any clause's {@code > impl:} notes (steps 1 to 4): the
   * steering of a generation prompt, which shows each clause's notes with the clause (LLD §10.3).
   *
   * @param steering the rule sets of every layer
   * @param spec the spec, for its level and {@code steering:} IDs
   * @return the effective steering with its rendered markdown and hash
   */
  public static EffectiveSteering resolve(final LoadedSteering steering, final Spec spec) {
    return effective(withOverrides(active(steering, spec)));
  }

  private static EffectiveSteering effective(final List<RuleSet> sets) {
    final String markdown = render(sets);
    final EffectiveSteering lintsOnly = new EffectiveSteering(sets, markdown, "");
    return new EffectiveSteering(
        sets, markdown, Hashes.sha256(markdown + "\n" + canonicalJson(lintsOnly.lints())));
  }

  /** Later sets replace earlier ones with the same ID; then level and opt-in filters apply. */
  private static List<RuleSet> active(final LoadedSteering steering, final Spec spec) {
    final Map<String, RuleSet> byId = new LinkedHashMap<>();
    for (final RuleSet set : steering.ruleSets()) {
      byId.remove(set.id());
      byId.put(set.id(), set);
    }
    final Level level = spec.level();
    final Set<String> named = Set.copyOf(spec.steering());
    final List<RuleSet> sets = new ArrayList<>();
    for (final RuleSet set : byId.values()) {
      if (set.appliesTo(level) && !set.optional() && !named.contains(set.id())) {
        sets.add(set);
      }
    }
    for (final String id : spec.steering().stream().distinct().toList()) {
      Optional.ofNullable(byId.get(id)).filter(set -> set.appliesTo(level)).ifPresent(sets::add);
    }
    return sets;
  }

  /** Each set's {@code overrides} remove those rules from the sets before it. */
  private static List<RuleSet> withOverrides(final List<RuleSet> active) {
    final List<RuleSet> sets = new ArrayList<>(active);
    for (int i = 0; i < sets.size(); i++) {
      final Set<String> overrides = Set.copyOf(sets.get(i).overrides());
      for (int j = 0; j < i && !overrides.isEmpty(); j++) {
        sets.set(j, without(sets.get(j), overrides));
      }
    }
    return sets;
  }

  private static RuleSet without(final RuleSet set, final Set<String> ruleIds) {
    return new RuleSet(
        set.id(),
        set.title(),
        set.appliesTo(),
        set.overrides(),
        set.optional(),
        set.rules().stream().filter(rule -> !ruleIds.contains(rule.id())).toList(),
        set.body(),
        set.origin());
  }

  /** The clause's {@code > impl:} notes as the synthetic set {@code clause.<ID>}. */
  private static Optional<RuleSet> notes(final Spec spec, final Clause clause) {
    if (clause.implNotes().isEmpty()) {
      return Optional.empty();
    }
    final String id = clause.id().value();
    return Optional.of(
        new RuleSet(
            RuleSetReader.CLAUSE_PREFIX + id,
            id + " implementation notes",
            List.of(Level.values()),
            List.of(),
            false,
            List.of(),
            String.join("\n", clause.implNotes()),
            spec.path().toString().replace('\\', '/') + "#" + id));
  }

  /** {@code ## title}, a blank line and the body per set, separated by blank lines. */
  private static String render(final List<RuleSet> sets) {
    return sets.stream()
        .map(set ->
            "## " + set.title() + "\n" + (set.body().isEmpty() ? "" : "\n" + set.body() + "\n"))
        .collect(Collectors.joining("\n"));
  }

  private static String canonicalJson(final List<SteeringLint> lints) {
    final ArrayNode array = JSON.createArrayNode();
    for (final SteeringLint lint : lints) {
      array
          .addObject()
          .put("ruleId", lint.ruleId())
          .put("check", lint.check())
          .put("argument", lint.argument());
    }
    return JSON.writeValueAsString(array);
  }
}
