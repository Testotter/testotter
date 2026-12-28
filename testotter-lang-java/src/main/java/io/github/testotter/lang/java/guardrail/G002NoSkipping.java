package io.github.testotter.lang.java.guardrail;

import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.ArrayList;
import java.util.List;

/**
 * G002: no {@code @Disabled}, {@code @Ignore} or other conditional annotation ({@code @Disabled*},
 * {@code @Enabled*}), and no assumptions ({@code assume*}, {@code assuming*}) of JUnit or AssertJ.
 */
final class G002NoSkipping extends JavaRule {

  G002NoSkipping() {
    super("G002");
  }

  @Override
  List<GuardrailViolation> check(
      final JavaFile java,
      final GeneratedFileView file,
      final ClauseView clause,
      final EffectiveSteeringView steering) {
    final List<GuardrailViolation> violations = new ArrayList<>();
    for (final AnnotationExpr annotation : java.unit().findAll(AnnotationExpr.class)) {
      final String name = Ast.simple(annotation);
      if ("Ignore".equals(name) || name.startsWith("Disabled") || name.startsWith("Enabled")) {
        violations.add(at(annotation, "@" + name + " skips tests; remove it, every test must run"));
      }
    }
    for (final MethodCallExpr call : java.unit().findAll(MethodCallExpr.class)) {
      final String name = call.getNameAsString();
      if ((name.startsWith("assume") || name.startsWith("assuming"))
          && java.owners(call).stream().anyMatch(G002NoSkipping::testLibrary)) {
        violations.add(
            at(call, name + " can skip the test; set up the state the clause needs instead"));
      }
    }
    return violations;
  }

  private static boolean testLibrary(final String owner) {
    return owner.startsWith("org.junit.") || owner.startsWith("org.assertj.");
  }
}
