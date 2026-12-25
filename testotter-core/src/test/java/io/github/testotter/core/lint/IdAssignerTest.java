package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.spec.ParsedSpec;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** TOL001 fixes: prefix choice and the next free number (LLD §6, T1.5). */
class IdAssignerTest {

  private static final String FRONT = "---\ntestotter: 1\nlevel: unit\nsubject: A\n---\n";

  private static List<Optional<Fix>> fixes(
      final LintFixture.Stubs stubs, final ParsedSpec... specs) {
    return LintFixture.lint(new Tol001HeadingWithoutId(), stubs, specs).stream()
        .map(LintFinding::fix)
        .toList();
  }

  private static Optional<Fix> fix(final ParsedSpec spec) {
    return fixes(new LintFixture.Stubs(), spec).get(0);
  }

  private static Optional<Fix> line(final int line, final String text) {
    return Optional.of(new Fix(line, Optional.of(text)));
  }

  @Test
  void usesIdPrefixFirst() {
    assertThat(
            fix(
                spec(
                    "---\ntestotter: 1\nlevel: unit\nsubject: A\nidPrefix: PAY\n---\n## REFUND-001 R\nThen a\n## New\n")))
        .isEqualTo(line(9, "## PAY-001 New"));
  }

  @Test
  void otherwiseUsesTheDominantPrefixAndTheNextNumberInTheModuleAndLocks() {
    final LintFixture.Stubs stubs = new LintFixture.Stubs().lockEntry("REFUND-004", "REFUND-007");

    assertThat(
            fixes(
                stubs,
                spec(
                    "specs/a.md",
                    FRONT
                        + "## REFUND-001 A\n## CAPTURE-002 B\n## REFUND-002 C\n## First\n##   Second  \n"),
                spec("specs/b.md", FRONT + "## REFUND-005 D\n")))
        .containsExactly(line(9, "## REFUND-008 First"), line(10, "##   REFUND-009 Second  "));
  }

  @Test
  void tiesBetweenPrefixesGoToTheAlphabeticallyFirst() {
    assertThat(fix(spec(FRONT + "## REFUND-001 A\n## CAPTURE-001 B\n## New\n")))
        .isEqualTo(line(8, "## CAPTURE-002 New"));
  }

  @ParameterizedTest
  @CsvSource({
    "specs/refund.md, REFUND",
    "specs/payment/refund-window.md, REFUNDWINDOW",
    "specs/a-very-long-name-for-a-spec.md, AVERYLONGNAMEFOR",
    "specs/README, README",
    "specs/.hidden, HIDDEN"
  })
  void withoutIdsOrIdPrefixDerivesThePrefixFromTheFileName(final String path, final String prefix) {
    assertThat(fix(spec(path, FRONT + "## Refund\n")))
        .isEqualTo(line(6, "## " + prefix + "-001 Refund"));
  }

  @ParameterizedTest
  @CsvSource({"specs/1.md", "specs/a.md", "specs/---.md"})
  void anUnderivablePrefixLeavesTol001Unfixed(final String path) {
    assertThat(fix(spec(path, FRONT + "## Refund\n"))).isEmpty();
  }

  @Test
  void anInvalidIdPrefixLeavesTol001Unfixed() {
    assertThat(
            fix(spec("---\ntestotter: 1\nlevel: unit\nsubject: A\nidPrefix: pay\n---\n## New\n")))
        .isEmpty();
  }

  @Test
  void blankOrIdOnlyHeadingsAreNotFixed() {
    assertThat(fixes(new LintFixture.Stubs(), spec(FRONT + "## REFUND-001\n##\n")))
        .containsExactly(Optional.empty(), Optional.empty());
  }
}
