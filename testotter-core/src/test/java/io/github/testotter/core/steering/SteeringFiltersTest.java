package io.github.testotter.core.steering;

import static io.github.testotter.core.steering.SteeringFixture.doc;
import static io.github.testotter.core.steering.SteeringFixture.source;
import static io.github.testotter.core.steering.SteeringFixture.unit;
import static io.github.testotter.core.steering.SteeringResolverTest.bodies;
import static io.github.testotter.core.steering.SteeringResolverTest.load;
import static io.github.testotter.spi.steering.SteeringLayer.PACK;
import static io.github.testotter.spi.steering.SteeringLayer.REPO;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Level filter, opt-in sets and the TOL011 lookup (LLD §7.2, T2.2). */
class SteeringFiltersTest {

  @Test
  void appliesToFiltersByTheSpecLevel() {
    final LoadedSteering steering =
        load(
            source(
                REPO,
                0,
                "r",
                doc("r/unit.md", "id: unit-only\nappliesTo: [unit]\n", "unit"),
                doc("r/it.md", "id: it-only\nappliesTo: [integration]\n", "it")));

    assertThat(bodies(steering, unit(""))).containsExactly("unit");
    assertThat(bodies(steering, SteeringFixture.spec("integration", "", "Then ok\n")))
        .containsExactly("it");
  }

  @Test
  void optionalSetsApplyOnlyWhenTheSpecNamesThem() {
    final LoadedSteering steering =
        load(
            source(
                REPO,
                0,
                "r",
                doc("r/clock.md", "id: fixed-clock\noptional: true\n", "clock"),
                doc("r/assertj.md", "id: assertj\n", "assertj"),
                doc("r/junit.md", "id: junit\n", "junit"),
                doc("r/it.md", "id: it-clock\noptional: true\nappliesTo: [integration]\n", "it")));

    assertThat(bodies(steering, unit(""))).containsExactly("assertj", "junit");
    assertThat(bodies(steering, unit("fixed-clock, assertj, unknown, it-clock, fixed-clock")))
        .containsExactly("junit", "clock", "assertj");
  }

  @Test
  void definedRuleSetsIncludeOptionalOnes() {
    final LoadedSteering steering =
        load(source(PACK, 0, "p", doc("p/c.md", "id: fixed-clock\noptional: true\n", "")));

    assertThat(steering.isDefined("fixed-clock")).isTrue();
    assertThat(steering.isDefined("assertj")).isFalse();
    assertThat(LoadedSteering.of(List.of()).ruleSets()).isEmpty();
  }
}
