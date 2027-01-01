package io.github.testotter.core.lint;

import java.util.List;

/** The built-in lint rules. */
final class Rules {

  private Rules() {}

  static List<LintRule> builtIn() {
    return List.of(
        new Tol001HeadingWithoutId(),
        new Tol002DuplicateClauseId(),
        new Tol003NoObservableOutcome(),
        new Tol004VagueTiming(),
        new Tol005UnitSubject(),
        new Tol006IntegrationDriver(),
        new Tol007UnknownRenameSource(),
        new Tol008TooManySteps(),
        new Tol009TableHeaderNames(),
        new Tol010UnknownFrontMatterKey(),
        new Tol011UnknownSteering(),
        new Tol012CompletedRename(),
        new Tol013InvalidSyntax(),
        new Tol014IneffectiveKey(),
        new Tol015TestClassName(),
        new Tol016DuplicateMethodName(),
        new Tol020InvalidPending());
  }
}
