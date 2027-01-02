package io.github.testotter.lang.java;

import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MemberValuePair;
import com.github.javaparser.ast.expr.NormalAnnotationExpr;
import com.github.javaparser.ast.expr.SingleMemberAnnotationExpr;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import com.github.javaparser.ast.nodeTypes.NodeWithAnnotations;
import java.nio.file.Path;
import java.util.Optional;

/** Reads annotations by simple name, so qualified and simple uses match alike (LLD §9.2). */
final class Annotations {

  private Annotations() {}

  /** Finds the first annotation whose simple name is {@code simpleName}. */
  static Optional<AnnotationExpr> find(final NodeWithAnnotations<?> node, final String simpleName) {
    return node.getAnnotations().stream()
        .filter(a -> a.getName().getIdentifier().equals(simpleName))
        .findFirst();
  }

  /**
   * Reads a string-literal attribute; {@code value} may also be the single member. Other
   * expressions, such as constants, read as absent.
   */
  static Optional<String> text(final AnnotationExpr annotation, final String name) {
    return literal(annotation, name).map(StringLiteralExpr::asString);
  }

  /** The string literal of an attribute; {@code value} may also be the single member. */
  static Optional<StringLiteralExpr> literal(final AnnotationExpr annotation, final String name) {
    final Optional<Expression> value;
    if (annotation instanceof SingleMemberAnnotationExpr single) {
      value = "value".equals(name) ? Optional.of(single.getMemberValue()) : Optional.empty();
    } else if (annotation instanceof NormalAnnotationExpr normal) {
      value =
          normal.getPairs().stream()
              .filter(pair -> pair.getNameAsString().equals(name))
              .map(MemberValuePair::getValue)
              .findFirst();
    } else {
      value = Optional.empty();
    }
    return value.filter(Expression::isStringLiteralExpr).map(Expression::asStringLiteralExpr);
  }

  /** Returns the first line of a parsed node. */
  static int begin(final Node node) {
    return node.getBegin().orElseThrow().line;
  }

  /**
   * Reads the {@code value} of an annotation that names something, such as a spec, clause or
   * driver; it must be a string literal.
   *
   * @throws io.github.testotter.model.TestotterException {@code TOE-302} otherwise
   */
  static String requiredValue(final Path file, final AnnotationExpr annotation, final String kind) {
    return text(annotation, "value")
        .orElseThrow(() ->
            JavaErrors.unparseableSource(
                JavaSources.slashes(file),
                kind + " at line " + begin(annotation) + " needs a string literal",
                null));
  }
}
