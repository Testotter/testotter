package io.github.testotter.core.steering;

import static io.github.testotter.core.steering.SteeringFixture.doc;
import static io.github.testotter.core.steering.SteeringFixture.source;
import static io.github.testotter.core.steering.SteeringFixture.unit;
import static io.github.testotter.spi.steering.SteeringLayer.REPO;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.Spec;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.SteeringLint;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** {@code steeringHash} (LLD §7.2, §8, T2.2). */
class SteeringHashTest {

  private static final String YAML =
      "id: assertj\ntitle: AssertJ\nrules:\n  - id: a.no-hamcrest\n    lint: {forbidImport: org.hamcrest.*}\n";
  private static final String BODY = "Use AssertJ.";

  private static EffectiveSteering resolve(
      final String origin, final String yaml, final String body) {
    final Spec spec = unit("");
    return SteeringResolver.resolve(
        SteeringResolverTest.load(source(REPO, 0, "r", doc(origin, yaml, body))),
        spec,
        spec.clauses().get(0));
  }

  @Test
  void isStableAcrossRunsAndIgnoresWhereTheFileLives() {
    final EffectiveSteering effective = resolve("r/assertj.md", YAML, BODY);

    assertThat(effective.hash())
        .isEqualTo(resolve("moved/assertj.md", YAML, BODY).hash())
        .isEqualTo(Hashes.EXPECTED);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "title: AssertJ | title: AssertJ rules",
        "org.hamcrest.* | org.hamcrest.Matchers",
        "forbidImport | requireImport",
        "a.no-hamcrest | a.no-matchers"
      })
  void changesWhenAnyRuleTextChanges(final String from, final String to) {
    assertThat(resolve("r/a.md", YAML.replace(from, to), BODY).hash())
        .isNotEqualTo(resolve("r/a.md", YAML, BODY).hash());
  }

  @Test
  void changesWhenTheGuidanceChanges() {
    assertThat(resolve("r/a.md", YAML, "Use AssertJ only.").hash())
        .isNotEqualTo(resolve("r/a.md", YAML, BODY).hash());
  }

  @Test
  void theViewCarriesMarkdownHashAndLints() {
    final EffectiveSteering effective = resolve("r/a.md", YAML, BODY);

    assertThat(effective.view())
        .isEqualTo(
            new EffectiveSteeringView(
                "## AssertJ\n\nUse AssertJ.\n",
                effective.hash(),
                List.of(new SteeringLint("a.no-hamcrest", "forbidImport", "org.hamcrest.*"))));
  }

  /** The hash of the fixture, computed once; it must never change between runs or platforms. */
  private static final class Hashes {
    static final String EXPECTED =
        "sha256:37e280ecabfe0ba86f4a6f082f799fce949e99d8468923ac5c73d728569a0331";
  }
}
