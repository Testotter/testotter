package io.github.testotter.lang.java.guardrail;

import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.expr.MethodCallExpr;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * G008: no reflection: no {@code setAccessible}, {@code trySetAccessible} or {@code getDeclared*}
 * calls, and no imports from {@code java.lang.reflect} or {@code java.lang.invoke}.
 */
final class G008NoReflection extends JavaRule {

  /** Reflective calls, on any receiver. */
  private static final Set<String> CALLS =
      Set.of(
          "setAccessible",
          "trySetAccessible",
          "getDeclaredField",
          "getDeclaredFields",
          "getDeclaredMethod",
          "getDeclaredMethods",
          "getDeclaredConstructor",
          "getDeclaredConstructors");

  G008NoReflection() {
    super("G008");
  }

  @Override
  List<GuardrailViolation> check(
      final JavaFile java,
      final GeneratedFileView file,
      final ClauseView clause,
      final EffectiveSteeringView steering) {
    final List<GuardrailViolation> violations = new ArrayList<>();
    for (final ImportDeclaration imp : java.imports()) {
      final String name = imp.getNameAsString();
      if (name.startsWith("java.lang.reflect") || name.startsWith("java.lang.invoke")) {
        violations.add(
            at(imp, "import of " + name + "; test through the public API, not reflection"));
      }
    }
    for (final MethodCallExpr call : java.unit().findAll(MethodCallExpr.class)) {
      if (CALLS.contains(call.getNameAsString())) {
        violations.add(
            at(
                call,
                call.getNameAsString()
                    + " is reflection; test through the public API of the subject"));
      }
    }
    return violations;
  }
}
