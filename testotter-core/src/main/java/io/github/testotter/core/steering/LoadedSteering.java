package io.github.testotter.core.steering;

import io.github.testotter.core.lint.SteeringLookup;
import io.github.testotter.spi.steering.RuleSetDocument;
import io.github.testotter.spi.steering.SteeringSource;
import io.github.testotter.spi.steering.SteeringSourceContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Every rule set of every steering source, in resolution order: by layer (packs, repo, module),
 * then by source {@code order()} and ID, then in the order each source returns its documents (LLD
 * §7.2, §23.5). Also answers the lint question whether a rule-set ID exists (TOL011).
 */
public final class LoadedSteering implements SteeringLookup {

  private static final Comparator<SteeringSource> SOURCE_ORDER =
      Comparator.comparing(SteeringSource::layer)
          .thenComparingInt(SteeringSource::order)
          .thenComparing(SteeringSource::id);

  private final List<RuleSet> ruleSets;

  private LoadedSteering(final List<RuleSet> ruleSets) {
    this.ruleSets = List.copyOf(ruleSets);
  }

  /**
   * Loads and parses the documents of every source.
   *
   * @param sources the steering sources, in any order
   * @param context the project the sources load for
   * @return the loaded steering
   * @throws InvalidSteeringException if a document is not a valid steering file
   */
  public static LoadedSteering load(
      final List<SteeringSource> sources, final SteeringSourceContext context) {
    final List<RuleSet> sets = new ArrayList<>();
    for (final SteeringSource source : sources.stream().sorted(SOURCE_ORDER).toList()) {
      for (final RuleSetDocument document : source.load(context)) {
        sets.add(SteeringParser.parse(document));
      }
    }
    return new LoadedSteering(sets);
  }

  /**
   * Wraps already parsed rule sets.
   *
   * @param ruleSets the rule sets, in resolution order
   * @return the loaded steering
   */
  public static LoadedSteering of(final List<RuleSet> ruleSets) {
    return new LoadedSteering(ruleSets);
  }

  /**
   * Returns the rule sets.
   *
   * @return every rule set, in resolution order
   */
  public List<RuleSet> ruleSets() {
    return ruleSets;
  }

  @Override
  public boolean isDefined(final String ruleSetId) {
    return ruleSets.stream().anyMatch(set -> set.id().equals(ruleSetId));
  }
}
