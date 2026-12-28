package io.github.testotter.lang.java.guardrail;

import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.ThrowStmt;
import com.github.javaparser.ast.type.ReferenceType;
import com.github.javaparser.ast.type.Type;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * G003: no empty {@code catch} block, and a {@code catch} of {@code Throwable}, {@code Exception}
 * or {@code RuntimeException} (also in a multi-catch) rethrows or asserts.
 */
final class G003NoSwallowedExceptions extends JavaRule {

  /** Broad exception types, by simple or qualified name. */
  private static final Set<String> BROAD =
      Set.of(
          "Throwable",
          "Exception",
          "RuntimeException",
          "java.lang.Throwable",
          "java.lang.Exception",
          "java.lang.RuntimeException");

  G003NoSwallowedExceptions() {
    super("G003");
  }

  @Override
  List<GuardrailViolation> check(
      final JavaFile java,
      final GeneratedFileView file,
      final ClauseView clause,
      final EffectiveSteeringView steering) {
    final List<GuardrailViolation> violations = new ArrayList<>();
    for (final CatchClause handler : java.unit().findAll(CatchClause.class)) {
      if (handler.getBody().getStatements().isEmpty()) {
        violations.add(
            at(handler, "empty catch block; assert the exception with assertThatThrownBy"));
      } else if (broad(handler.getParameter().getType())
          && handler.getBody().findFirst(ThrowStmt.class).isEmpty()
          && !AssertionCalls.asserts(handler.getBody())) {
        violations.add(
            at(
                handler,
                "catch of "
                    + handler.getParameter().getType()
                    + " neither rethrows nor asserts; let it fail the test or assert it"));
      }
    }
    return violations;
  }

  private static boolean broad(final Type type) {
    if (type.isUnionType()) {
      return type.asUnionType().getElements().stream()
          .map(ReferenceType::asString)
          .anyMatch(BROAD::contains);
    }
    return BROAD.contains(type.asString());
  }
}
