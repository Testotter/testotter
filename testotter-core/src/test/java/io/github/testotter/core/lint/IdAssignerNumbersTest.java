package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.spec.ParsedSpec;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** TOL001 fixes: heading forms and number widths (LLD §6, T1.5). */
class IdAssignerNumbersTest {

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
  void setextHeadingsAndWideNumbersAreFixed() {
    assertThat(
            fixes(new LintFixture.Stubs(), spec(FRONT + "## REFUND-1234 A\n  New one\n  ------\n")))
        .containsExactly(line(7, "  REFUND-1235 New one"));
  }

  @Test
  void numbersBeyondTheIdFormatAreNotAssigned() {
    assertThat(fix(spec(FRONT + "## REFUND-99999 A\n## New\n"))).isEmpty();
  }
}
