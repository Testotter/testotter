package io.github.testotter.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import io.github.testotter.core.lint.LintFinding;
import io.github.testotter.core.lint.Severity;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Small engine types. */
class EngineUnitsTest {

  @Test
  void warningsAloneDoNotFailLint() {
    final LintFinding warning =
        new LintFinding("TOL004", Severity.WARN, "specs/a.md", 3, "vague timing", Optional.empty());

    assertThat(new LintResult(List.of(warning), List.of(), "{}").failed()).isFalse();
  }

  @Test
  void nestedTestsBelongToTheirTopLevelClass() {
    assertThat(LockTargets.topLevelClass("a.Outer$Inner#m")).isEqualTo("a.Outer");
    assertThat(LockTargets.topLevelClass("a.Outer#m")).isEqualTo("a.Outer");
  }

  @Test
  void theDefaultEnvironmentDropsWarnings() {
    final EngineEnvironment env = EngineEnvironment.of(Path.of("project"), List.of());

    assertThat(env.outputDir()).isEqualTo(Path.of("project").resolve("build/testotter"));
    assertThat(env.layout()).isEmpty();
    assertThatCode(() -> env.warnings().accept("ignored")).doesNotThrowAnyException();
  }
}
