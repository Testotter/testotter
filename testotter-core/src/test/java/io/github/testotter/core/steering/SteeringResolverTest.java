package io.github.testotter.core.steering;

import static io.github.testotter.core.steering.SteeringFixture.doc;
import static io.github.testotter.core.steering.SteeringFixture.source;
import static io.github.testotter.core.steering.SteeringFixture.unit;
import static io.github.testotter.spi.steering.SteeringLayer.MODULE;
import static io.github.testotter.spi.steering.SteeringLayer.PACK;
import static io.github.testotter.spi.steering.SteeringLayer.REPO;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.Spec;
import io.github.testotter.spi.guardrail.SteeringLint;
import io.github.testotter.spi.steering.SteeringSource;
import io.github.testotter.spi.steering.SteeringSourceContext;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Layer precedence, overrides, filters and clause notes (LLD §7.2, T2.2). */
class SteeringResolverTest {

  private static final SteeringSourceContext CONTEXT = new SteeringSourceContext(Path.of("."));

  static LoadedSteering load(final SteeringSource... sources) {
    return LoadedSteering.load(List.of(sources), CONTEXT);
  }

  static List<String> bodies(final LoadedSteering steering, final Spec spec) {
    return SteeringResolver.resolve(steering, spec, spec.clauses().get(0)).sets().stream()
        .map(RuleSet::body)
        .toList();
  }

  @Test
  void laterLayersReplaceRuleSetsWithTheSameId() {
    final LoadedSteering steering =
        load(
            source(MODULE, 0, "m", doc("m/assertj.md", "id: assertj\n", "module")),
            source(REPO, 0, "r", doc("r/assertj.md", "id: assertj\n", "repo")),
            source(
                PACK,
                0,
                "p",
                doc("p/assertj.md", "id: assertj\n", "pack"),
                doc("p/junit.md", "id: junit\n", "junit")));

    assertThat(bodies(steering, unit(""))).containsExactly("junit", "module");
  }

  @Test
  void orderAndThenIdDecideWithinALayer() {
    final LoadedSteering steering =
        load(
            source(REPO, 1, "a-late", doc("late.md", "id: shared\n", "late")),
            source(REPO, 0, "b-early", doc("early.md", "id: shared\n", "early")),
            source(REPO, 0, "a-early", doc("first.md", "id: first\n", "first")));

    assertThat(steering.ruleSets())
        .extracting(RuleSet::origin)
        .containsExactly("first.md", "early.md", "late.md");
    assertThat(bodies(steering, unit(""))).containsExactly("first", "late");
  }

  @Test
  void overridesRemoveRulesOfEarlierSets() {
    final LoadedSteering steering =
        load(
            source(
                PACK,
                0,
                "p",
                doc(
                    "p/assertj.md",
                    """
                    id: assertj
                    rules:
                      - id: a.no-hamcrest
                        lint: {forbidImport: org.hamcrest.*}
                      - id: a.prose
                    """,
                    "pack")),
            source(
                REPO,
                0,
                "r",
                doc(
                    "r/team.md",
                    """
                    id: team
                    overrides: [a.no-hamcrest]
                    rules:
                      - id: t.max
                        lint: {maxTimeoutSeconds: 5}
                    """,
                    "team")));

    final EffectiveSteering effective =
        SteeringResolver.resolve(steering, unit(""), unit("").clauses().get(0));

    assertThat(effective.sets().get(0).rules())
        .extracting(SteeringRule::id)
        .containsExactly("a.prose");
    assertThat(effective.lints())
        .containsExactly(new SteeringLint("t.max", "maxTimeoutSeconds", "5"));
  }

  @Test
  void overridesApplyOnlyWhereTheOverridingSetApplies() {
    final LoadedSteering steering =
        load(
            source(PACK, 0, "p", doc("p/a.md", "id: a1\nrules:\n  - id: a.rule\n", "a")),
            source(
                REPO,
                0,
                "r",
                doc("r/it.md", "id: it\nappliesTo: [integration]\noverrides: [a.rule]\n", "it")));

    final Spec spec = unit("");
    assertThat(SteeringResolver.resolve(steering, spec, spec.clauses().get(0)).sets())
        .singleElement()
        .satisfies(
            set -> assertThat(set.rules()).extracting(SteeringRule::id).containsExactly("a.rule"));
    final Spec integration = SteeringFixture.spec("integration", "", "Then it works\n");
    assertThat(SteeringResolver.resolve(steering, integration, integration.clauses().get(0)).sets())
        .extracting(set -> set.rules().size())
        .containsExactly(0, 0);
  }

  @Test
  void clauseImplNotesComeLastAsASyntheticSet() {
    final LoadedSteering steering = load(source(REPO, 0, "r", doc("r/a.md", "id: a1\n", "a")));
    final Spec spec =
        SteeringFixture.spec(
            "unit", "", "Then it works\n\n> impl: use FixedClock\n> impl: never sleep\n");

    final List<RuleSet> sets =
        SteeringResolver.resolve(steering, spec, spec.clauses().get(0)).sets();

    assertThat(sets).hasSize(2);
    assertThat(sets.get(1))
        .isEqualTo(
            new RuleSet(
                "clause.REFUND-001",
                "REFUND-001 implementation notes",
                List.of(io.github.testotter.model.Level.values()),
                List.of(),
                false,
                List.of(),
                "use FixedClock\nnever sleep",
                "specs/refund.md#REFUND-001"));
  }

  @Test
  void specSteeringLeavesOutTheClauseNotes() {
    final LoadedSteering steering = load(source(REPO, 0, "r", doc("r/a.md", "id: a1\n", "a")));
    final Spec spec = SteeringFixture.spec("unit", "", "Then it works\n\n> impl: use FixedClock\n");

    final EffectiveSteering specLevel = SteeringResolver.resolve(steering, spec);
    final EffectiveSteering clauseLevel =
        SteeringResolver.resolve(steering, spec, spec.clauses().get(0));

    assertThat(specLevel.sets()).extracting(RuleSet::id).containsExactly("a1");
    assertThat(specLevel.renderedMarkdown()).isEqualTo("## a1\n\na\n");
    assertThat(specLevel.hash()).isNotEqualTo(clauseLevel.hash());
    assertThat(SteeringResolver.resolve(steering, unit("")).hash())
        .isEqualTo(SteeringResolver.resolve(steering, unit(""), unit("").clauses().get(0)).hash());
  }

  @Test
  void rendersEverySetAsASection() {
    final LoadedSteering steering =
        load(
            source(
                REPO,
                0,
                "r",
                doc("r/a.md", "id: a1\ntitle: First\n", "Line one.\nLine two."),
                doc("r/b.md", "id: b1\n", "")));

    final Spec spec = unit("");
    assertThat(SteeringResolver.resolve(steering, spec, spec.clauses().get(0)).renderedMarkdown())
        .isEqualTo("## First\n\nLine one.\nLine two.\n\n## b1\n");
  }
}
