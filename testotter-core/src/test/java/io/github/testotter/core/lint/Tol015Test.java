package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.UNIT;
import static io.github.testotter.core.lint.LintFixture.lint;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import io.github.testotter.model.Spec;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.lang.FilePlanSettings;
import io.github.testotter.spi.lang.GeneratedFilePlan;
import io.github.testotter.spi.lang.LanguageAdapter;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class Tol015Test {

  private static final String INTEGRATION =
      "---\ntestotter: 1\nlevel: integration\ndriver: payments-api\n---\n";
  private static final String PROBLEM =
      "integration spec specs/refund.md has no 'testClass' and generate.integrationPackage is not"
          + " set";

  private final LintRule rule = new Tol015TestClassName();

  @Test
  void reportsAnIntegrationSpecWhoseClassCannotBePlannedAtItsLevelLine() {
    final LintFixture.Stubs stubs =
        new LintFixture.Stubs()
            .classProblem("specs/refund.md", PROBLEM)
            .classProblem("specs/ok.md", "unused");

    assertThat(lint(rule, stubs, spec(INTEGRATION)))
        .extracting(LintFinding::line, LintFinding::severity, LintFinding::message)
        .containsExactly(tuple(3, Severity.ERROR, PROBLEM));
  }

  @Test
  void unitSpecsInvalidSpecsAndPlannableClassesPass() {
    final LintFixture.Stubs stubs =
        new LintFixture.Stubs()
            .classProblem("specs/u.md", "unit specs are not asked")
            .classProblem("specs/noise.md", "invalid specs are not asked");

    assertThat(
            lint(
                rule,
                stubs,
                spec("specs/u.md", UNIT),
                spec("specs/noise.md", "---\ntestotter: 1\nlevel: integration\n---\n"),
                spec(INTEGRATION)))
        .isEmpty();
  }

  @Test
  void theAdapterLookupReportsTheMessageOfThePlanningError() {
    final List<FilePlanSettings> seen = new ArrayList<>();
    final FilePlanSettings settings = new FilePlanSettings(List.of("specs"), Optional.empty());
    final TestClassLookup lookup = TestClassLookup.planned(adapter(seen), settings);

    assertThat(lookup.problem(spec(INTEGRATION).spec().orElseThrow())).contains(PROBLEM);
    assertThat(lookup.problem(spec(UNIT).spec().orElseThrow())).isEmpty();
    assertThat(seen).containsExactly(settings, settings);
  }

  /** An adapter whose {@code planFile} fails for specs with a driver, recording the settings. */
  private static LanguageAdapter adapter(final List<FilePlanSettings> seen) {
    return (LanguageAdapter)
        Proxy.newProxyInstance(
            Thread.currentThread().getContextClassLoader(),
            new Class<?>[] {LanguageAdapter.class},
            (proxy, method, args) -> plan((Spec) args[0], (FilePlanSettings) args[1], seen));
  }

  private static GeneratedFilePlan plan(
      final Spec spec, final FilePlanSettings settings, final List<FilePlanSettings> seen) {
    seen.add(settings);
    spec.driver()
        .ifPresent(driver -> {
          throw new TestotterException("TOE-303", PROBLEM, "set testClass");
        });
    return new GeneratedFilePlan(Path.of("A.java"), "A");
  }
}
