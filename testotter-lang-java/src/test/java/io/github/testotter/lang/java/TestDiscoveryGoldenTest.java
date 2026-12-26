package io.github.testotter.lang.java;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Pending;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.DiscoveryProblem;
import io.github.testotter.spi.lang.TestDiscovery;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Test discovery over the {@code discovery} fixture source sets (LLD §9.2, T3.3). */
class TestDiscoveryGoldenTest {

  private static final Path ROOT = JavaFixture.resource("/discovery");

  private static String golden() throws IOException {
    try (InputStream in =
        TestDiscoveryGoldenTest.class.getResourceAsStream("/golden/discovery/discovery.txt")) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private static String render(final TestDiscovery discovery) {
    final StringBuilder out = new StringBuilder(4096);
    for (final DiscoveredTest test : discovery.tests()) {
      out.append(test.id())
          .append(" | ")
          .append(relative(test.file()))
          .append(':')
          .append(test.range().startLine())
          .append('-')
          .append(test.range().endLine())
          .append(test.managed() ? " | managed" : " | hand-written")
          .append(" | clause=")
          .append(test.clause().map(ClauseId::value).orElse("-"))
          .append(" | spec=")
          .append(test.specPath().orElse("-"))
          .append(" | exempt=")
          .append(test.exemptReason().map(r -> "'" + r + "'").orElse("-"))
          .append(" | pending=")
          .append(test.pending().map(TestDiscoveryGoldenTest::pending).orElse("-"))
          .append('\n');
    }
    for (final DiscoveryProblem problem : discovery.problems()) {
      out.append(problem.code())
          .append(' ')
          .append(relative(problem.file()))
          .append(':')
          .append(problem.line())
          .append(' ')
          .append(problem.message())
          .append('\n');
    }
    return out.toString();
  }

  private static String pending(final Pending pending) {
    return pending.ticket() + "@" + pending.until();
  }

  private static String relative(final Path file) {
    return JavaSources.slashes(ROOT.relativize(file));
  }

  @Test
  void fixtureSourceSetsMatchTheGoldenFile() throws IOException {
    final TestDiscovery discovery =
        new JavaLanguageAdapter()
            .discoverTests(
                JavaFixture.testLayout(
                    List.of(ROOT.resolve("managed")), List.of(ROOT.resolve("hand"))));

    assertThat(render(discovery)).isEqualTo(golden());
  }

  @Test
  void missingRootsHaveNoTests() {
    final TestDiscovery discovery =
        new JavaLanguageAdapter()
            .discoverTests(
                JavaFixture.testLayout(
                    List.of(ROOT.resolve("absent")), List.of(ROOT.resolve("hand/README.txt"))));

    assertThat(discovery.tests()).isEmpty();
    assertThat(discovery.problems()).isEmpty();
  }

  @Test
  void managedTestsCarryTheirClauseAndSpec() {
    final DiscoveredTest first =
        new JavaLanguageAdapter()
            .discoverTests(JavaFixture.testLayout(List.of(ROOT.resolve("managed")), List.of()))
            .tests()
            .get(0);

    assertThat(first.id()).isEqualTo("com.acme.RefundSpecTest#fullRefund");
    assertThat(first.managed()).isTrue();
    assertThat(first.clause()).contains(new ClauseId("REFUND-001"));
    assertThat(first.specPath()).isEqualTo(Optional.of("specs/refund.md"));
  }
}
