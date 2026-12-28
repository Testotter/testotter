package io.github.testotter.lang.java.guardrail;

import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import io.github.testotter.spi.guardrail.SteeringLint;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * G012: the lint counterparts of the effective steering (LLD §7.1): {@code forbidImport}, {@code
 * requireImport}, {@code forbidAnnotation}, {@code forbidCall} and {@code maxTimeoutSeconds}. Names
 * are resolved from the imports (static imports included); a name that may come from several
 * packages matches if one of them matches. Each message names the steering rule.
 */
final class G012SteeringLints extends JavaRule {

  G012SteeringLints() {
    super("G012");
  }

  @Override
  List<GuardrailViolation> check(
      final JavaFile java,
      final GeneratedFileView file,
      final ClauseView clause,
      final EffectiveSteeringView steering) {
    final List<GuardrailViolation> violations = new ArrayList<>();
    for (final SteeringLint lint : steering.lints()) {
      switch (lint.check()) {
        case "forbidImport" -> forbidImport(java, lint, violations);
        case "requireImport" -> requireImport(java, lint, violations);
        case "forbidAnnotation" -> forbidAnnotation(java, lint, violations);
        case "forbidCall" -> forbidCall(java, lint, violations);
        case "maxTimeoutSeconds" -> maxTimeout(java, lint, violations);
        default -> {
          // The steering parser accepts only the checks above (LLD §7.1).
        }
      }
    }
    return violations;
  }

  private void forbidImport(
      final JavaFile java, final SteeringLint lint, final List<GuardrailViolation> violations) {
    final Predicate<String> matches = matcher(lint);
    for (final ImportDeclaration imp : java.imports()) {
      final String name = importName(imp);
      if (matches.test(name)) {
        violations.add(at(imp, rule(lint) + " forbids the import " + name));
      }
    }
  }

  private void requireImport(
      final JavaFile java, final SteeringLint lint, final List<GuardrailViolation> violations) {
    final Predicate<String> matches = matcher(lint);
    if (java.imports().stream().map(G012SteeringLints::importName).noneMatch(matches)) {
      violations.add(
          at(Optional.empty(), rule(lint) + " requires an import matching " + lint.argument()));
    }
  }

  private void forbidAnnotation(
      final JavaFile java, final SteeringLint lint, final List<GuardrailViolation> violations) {
    final Predicate<String> matches = matcher(lint);
    for (final AnnotationExpr annotation : java.unit().findAll(AnnotationExpr.class)) {
      final Set<String> names = annotationNames(java, annotation);
      if (names.stream().anyMatch(matches)) {
        violations.add(
            at(
                annotation,
                rule(lint) + " forbids the annotation @" + annotation.getNameAsString()));
      }
    }
  }

  private void forbidCall(
      final JavaFile java, final SteeringLint lint, final List<GuardrailViolation> violations) {
    final Predicate<String> matches = matcher(lint);
    for (final MethodCallExpr call : java.unit().findAll(MethodCallExpr.class)) {
      final Optional<String> match =
          java.owners(call).stream()
              .map(owner -> owner + "." + call.getNameAsString())
              .filter(matches)
              .findFirst();
      match.ifPresent(name -> violations.add(at(call, rule(lint) + " forbids the call " + name)));
    }
  }

  private void maxTimeout(
      final JavaFile java, final SteeringLint lint, final List<GuardrailViolation> violations) {
    final long seconds = Long.parseLong(lint.argument());
    for (final Timeouts.Bound bound : Timeouts.of(java)) {
      // A bound that is not a literal is reported by G005.
      bound
          .duration()
          .filter(duration -> Timeouts.exceeds(duration, seconds))
          .ifPresent(duration ->
              violations.add(
                  at(
                      bound.node(),
                      rule(lint)
                          + " allows timeouts of at most "
                          + seconds
                          + " s, not "
                          + Timeouts.describe(duration))));
    }
  }

  private static Set<String> annotationNames(final JavaFile java, final AnnotationExpr annotation) {
    final List<String> names = Arrays.asList(annotation.getNameAsString().split("\\.", -1));
    return names.size() == 1 ? java.typeCandidates(names.get(0)) : java.chainOwners(names);
  }

  private static String importName(final ImportDeclaration imp) {
    return imp.getNameAsString() + (imp.isAsterisk() ? ".*" : "");
  }

  private static Predicate<String> matcher(final SteeringLint lint) {
    final Pattern pattern = Globs.compile(lint.argument());
    return name -> pattern.matcher(name).matches();
  }

  private static String rule(final SteeringLint lint) {
    return "steering rule " + lint.ruleId();
  }
}
