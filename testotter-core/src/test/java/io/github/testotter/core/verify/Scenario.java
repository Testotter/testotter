package io.github.testotter.core.verify;

import static io.github.testotter.core.verify.VerifyProject.CLASS;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.SourceRange;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import org.junit.jupiter.params.provider.Arguments;

/**
 * A verifier scenario: a change to the default {@link VerifyProject} and the state it leads to.
 *
 * @param change the change
 * @param observe reads the state of a clause or test
 * @param expected the expected state
 */
record Scenario(
    Consumer<VerifyProject> change,
    Function<VerifyProject, VerifyState> observe,
    VerifyState expected) {

  static final String FIRST = CLASS + "#first";
  static final String LEGACY = "com.acme.LegacyTest#legacy";
  static final String LEGACY_FILE = "src/test/java/com/acme/LegacyTest.java";

  static Function<VerifyProject, VerifyState> clause(final ClauseId id) {
    return project -> Verdicts.state(project.verify(), id);
  }

  static Function<VerifyProject, VerifyState> test(final String id) {
    return project -> Verdicts.testState(project.verify(), id).orElseThrow();
  }

  static Arguments scenario(
      final String name,
      final Consumer<VerifyProject> change,
      final Function<VerifyProject, VerifyState> observe,
      final VerifyState expected) {
    return Arguments.of(name, new Scenario(change, observe, expected));
  }

  static DiscoveredTest pendingTest(final String id, final ClauseId clause) {
    return new DiscoveredTest(
        id,
        VerifyProject.MANAGED_FILE,
        new SourceRange(5, 6),
        true,
        Optional.of(clause),
        Optional.of(VerifyProject.SPEC),
        Optional.empty(),
        Optional.of(VerifyProject.PENDING));
  }

  static DiscoveredTest copyOf(final DiscoveredTest test, final String id) {
    return new DiscoveredTest(
        id,
        test.file(),
        test.range(),
        test.managed(),
        test.clause(),
        test.specPath(),
        test.exemptReason(),
        test.pending());
  }
}
