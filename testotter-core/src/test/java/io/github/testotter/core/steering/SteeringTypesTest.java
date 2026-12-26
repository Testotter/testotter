package io.github.testotter.core.steering;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.testotter.core.steering.LintCheck.ForbidAnnotation;
import io.github.testotter.core.steering.LintCheck.ForbidCall;
import io.github.testotter.core.steering.LintCheck.ForbidImport;
import io.github.testotter.core.steering.LintCheck.MaxTimeoutSeconds;
import io.github.testotter.core.steering.LintCheck.RequireImport;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Validation of the steering types (LLD §7.1). */
class SteeringTypesTest {

  @Test
  void lintChecksExposeTheirSpiNameAndArgument() {
    assertThat(
            List.of(
                new ForbidImport("a.*"),
                new ForbidCall("b.C.m"),
                new ForbidAnnotation("c.D"),
                new RequireImport("e.F"),
                new MaxTimeoutSeconds(5)))
        .extracting(LintCheck::check, LintCheck::argument)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple("forbidImport", "a.*"),
            org.assertj.core.groups.Tuple.tuple("forbidCall", "b.C.m"),
            org.assertj.core.groups.Tuple.tuple("forbidAnnotation", "c.D"),
            org.assertj.core.groups.Tuple.tuple("requireImport", "e.F"),
            org.assertj.core.groups.Tuple.tuple("maxTimeoutSeconds", "5"));
  }

  @Test
  void lintChecksRejectInvalidArguments() {
    assertThatIllegalArgumentException().isThrownBy(() -> new ForbidImport(" "));
    assertThatIllegalArgumentException().isThrownBy(() -> new ForbidCall(""));
    assertThatIllegalArgumentException().isThrownBy(() -> new ForbidAnnotation("\t"));
    assertThatIllegalArgumentException().isThrownBy(() -> new RequireImport(" "));
    assertThatNullPointerException().isThrownBy(() -> new ForbidImport(null));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new MaxTimeoutSeconds(0))
        .withMessage("maxTimeoutSeconds must be at least 1: 0");
  }

  @Test
  void ruleSetNeedsALevel() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new RuleSet("a1", "A", List.of(), List.of(), false, List.of(), "", "o"))
        .withMessage("appliesTo must not be empty");
  }

  @Test
  void errorsPrintFileAndLine() {
    assertThat(new SteeringError("steering/a.md", 3, "bad")).hasToString("steering/a.md:3: bad");
  }

  @Test
  void anExceptionNeedsAtLeastOneError() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new InvalidSteeringException(List.of()))
        .withMessage("errors must not be empty");
  }
}
