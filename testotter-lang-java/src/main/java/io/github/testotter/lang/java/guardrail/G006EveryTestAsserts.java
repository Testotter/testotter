package io.github.testotter.lang.java.guardrail;

import com.github.javaparser.ast.body.MethodDeclaration;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.List;

/**
 * G006: every test method has at least one assertion call in its own body (helper methods do not
 * count): {@code assert*} (AssertJ, JUnit), {@code fail}, Mockito {@code verify*}, BDD {@code
 * then}, Awaitility {@code until} and {@code untilAsserted}.
 */
final class G006EveryTestAsserts extends JavaRule {

  G006EveryTestAsserts() {
    super("G006");
  }

  @Override
  List<GuardrailViolation> check(
      final JavaFile java,
      final GeneratedFileView file,
      final ClauseView clause,
      final EffectiveSteeringView steering) {
    return Ast.testMethods(java.unit()).stream()
        .filter(method -> method.getBody().map(body -> !AssertionCalls.asserts(body)).orElse(true))
        .map(this::violation)
        .toList();
  }

  private GuardrailViolation violation(final MethodDeclaration method) {
    return at(
        method,
        "test method "
            + method.getNameAsString()
            + " asserts nothing; assert the outcome of each Then step in the method itself");
  }
}
