package io.github.testotter.spi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.SourceRange;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.DiscoveryProblem;
import io.github.testotter.spi.lang.TestDiscovery;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** {@link TestDiscovery} and {@link DiscoveryProblem} (LLD §9.1, §23.10). */
class DiscoveryValuesTest {

  private static final Path FILE = Path.of("src/test/java/com/acme/LegacyTest.java");

  @Test
  void discoveryCopiesItsLists() {
    final List<DiscoveredTest> tests = new ArrayList<>();
    tests.add(
        new DiscoveredTest(
            "com.acme.LegacyTest#a",
            FILE,
            new SourceRange(3, 4),
            false,
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty()));
    final List<DiscoveryProblem> problems = new ArrayList<>();
    problems.add(new DiscoveryProblem("TOL020", FILE, 2, "@TestotterExempt has an empty reason"));

    final TestDiscovery discovery = new TestDiscovery(tests, problems);
    tests.clear();
    problems.clear();

    assertThat(discovery.tests()).hasSize(1);
    assertThat(discovery.problems())
        .singleElement()
        .extracting(DiscoveryProblem::line)
        .isEqualTo(2);
  }

  @Test
  void problemLinesStartAtOne() {
    assertThatThrownBy(() -> new DiscoveryProblem("TOL020", FILE, 0, "m"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("line must be at least 1: 0");
  }
}
