package io.github.testotter.core.verify;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Table-driven verifier test (T4.1): one fixture per state, plus the precedence cases of LLD §12.2
 * (edited test and changed spec, moved class, edited {@code @BeforeEach}).
 */
class VerifierStatesTest {

  static Stream<Arguments> allScenarios() {
    return Stream.of(
            StateScenarios.states(),
            EdgeScenarios.precedence(),
            EdgeScenarios.ownership(),
            EdgeScenarios.pending(),
            EdgeScenarios.orphans())
        .flatMap(stream -> stream);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("allScenarios")
  void scenarioLeadsToItsState(final String name, final Scenario scenario) {
    final VerifyProject project = new VerifyProject();
    scenario.change().accept(project);

    assertThat(scenario.observe().apply(project)).as(name).isEqualTo(scenario.expected());
  }
}
