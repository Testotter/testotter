package io.github.testotter.lang.java.guardrail;

import com.github.javaparser.ast.expr.MethodCallExpr;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.ArrayList;
import java.util.List;

/** G004: no {@code Thread.sleep}, nor {@code TimeUnit.<unit>.sleep}. */
final class G004NoThreadSleep extends JavaRule {

  G004NoThreadSleep() {
    super("G004");
  }

  @Override
  List<GuardrailViolation> check(
      final JavaFile java,
      final GeneratedFileView file,
      final ClauseView clause,
      final EffectiveSteeringView steering) {
    final List<GuardrailViolation> violations = new ArrayList<>();
    for (final MethodCallExpr call : java.unit().findAll(MethodCallExpr.class)) {
      if ("sleep".equals(call.getNameAsString())
          && java.owners(call).stream().anyMatch(G004NoThreadSleep::sleeper)) {
        violations.add(
            at(call, "do not sleep; wait for the outcome with Awaitility (untilAsserted)"));
      }
    }
    return violations;
  }

  private static boolean sleeper(final String owner) {
    return "java.lang.Thread".equals(owner) || owner.startsWith("java.util.concurrent.TimeUnit.");
  }
}
