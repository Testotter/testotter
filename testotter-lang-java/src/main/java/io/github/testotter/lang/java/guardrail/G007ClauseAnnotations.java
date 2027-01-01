package io.github.testotter.lang.java.guardrail;

import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MemberValuePair;
import com.github.javaparser.ast.expr.NormalAnnotationExpr;
import com.github.javaparser.ast.expr.SingleMemberAnnotationExpr;
import com.github.javaparser.ast.nodeTypes.NodeWithAnnotations;
import io.github.testotter.lang.java.MethodNames;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * G007: exactly one test method carries {@code @TestotterClause("<id>")} for the target clause, it
 * has the clause's method name ({@link MethodNames}, T10.10), and a top-level class carries
 * {@code @TestotterSpec("<spec path>")}. Values must be string literals.
 */
final class G007ClauseAnnotations extends JavaRule {

  G007ClauseAnnotations() {
    super("G007");
  }

  @Override
  List<GuardrailViolation> check(
      final JavaFile java,
      final GeneratedFileView file,
      final ClauseView clause,
      final EffectiveSteeringView steering) {
    final List<GuardrailViolation> violations = new ArrayList<>();
    final String id = clause.clause().id().value();
    final List<MethodDeclaration> methods =
        java.unit().findAll(MethodDeclaration.class).stream()
            .filter(m -> value(m, "TestotterClause").filter(id::equals).isPresent())
            .toList();
    if (methods.isEmpty()) {
      violations.add(
          at(Optional.empty(), "no method has @TestotterClause(\"" + id + "\"); add one test"));
    } else if (methods.size() > 1) {
      violations.add(
          at(
              methods.get(1),
              methods.size() + " methods have @TestotterClause(\"" + id + "\"); keep exactly one"));
    } else if (!Ast.testMethods(java.unit()).contains(methods.get(0))) {
      violations.add(
          at(
              methods.get(0),
              "method "
                  + methods.get(0).getNameAsString()
                  + " has @TestotterClause(\""
                  + id
                  + "\") but is not a test method; add @Test"));
    } else {
      final String expected = MethodNames.name(clause.clause().id(), clause.clause().title());
      final String name = methods.get(0).getNameAsString();
      if (!expected.equals(name)) {
        violations.add(
            at(
                methods.get(0),
                "the test method of " + id + " must be named " + expected + ", not " + name));
      }
    }
    final boolean spec =
        java.unit().getTypes().stream()
            .anyMatch(
                type -> value(type, "TestotterSpec").filter(clause.specPath()::equals).isPresent());
    if (!spec) {
      violations.add(
          at(
              java.unit().getTypes().stream().findFirst().flatMap(Ast::line),
              "the test class needs @TestotterSpec(\"" + clause.specPath() + "\")"));
    }
    return violations;
  }

  /** The string-literal {@code value} of an annotation, matched by simple name. */
  static Optional<String> value(final NodeWithAnnotations<?> node, final String annotation) {
    return node.getAnnotations().stream()
        .filter(a -> Ast.simple(a).equals(annotation))
        .findFirst()
        .flatMap(G007ClauseAnnotations::literal);
  }

  private static Optional<String> literal(final AnnotationExpr annotation) {
    Optional<Expression> value = Optional.empty();
    if (annotation instanceof SingleMemberAnnotationExpr single) {
      value = Optional.of(single.getMemberValue());
    } else if (annotation instanceof NormalAnnotationExpr normal) {
      value =
          normal.getPairs().stream()
              .filter(pair -> "value".equals(pair.getNameAsString()))
              .map(MemberValuePair::getValue)
              .findFirst();
    }
    return value
        .filter(Expression::isStringLiteralExpr)
        .map(v -> v.asStringLiteralExpr().asString());
  }
}
