package io.github.testotter.lang.java.guardrail;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.FieldAccessExpr;
import com.github.javaparser.ast.expr.NameExpr;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Syntax helpers shared by the rules. */
final class Ast {

  /** Test method annotations (LLD §9.2), matched by simple name. */
  private static final Set<String> TEST_ANNOTATIONS =
      Set.of("Test", "ParameterizedTest", "RepeatedTest", "TestFactory", "TestTemplate");

  private Ast() {}

  /** The test methods of every type in the file. */
  static List<MethodDeclaration> testMethods(final CompilationUnit unit) {
    return unit.findAll(MethodDeclaration.class).stream()
        .filter(
            m -> m.getAnnotations().stream().anyMatch(a -> TEST_ANNOTATIONS.contains(simple(a))))
        .toList();
  }

  /** The names of an expression made only of names and field accesses, such as {@code a.B.c}. */
  static Optional<List<String>> nameChain(final Expression expression) {
    if (expression instanceof NameExpr name) {
      final List<String> chain = new ArrayList<>();
      chain.add(name.getNameAsString());
      return Optional.of(chain);
    }
    if (expression instanceof FieldAccessExpr access) {
      return nameChain(access.getScope())
          .map(chain -> {
            chain.add(access.getNameAsString());
            return chain;
          });
    }
    return Optional.empty();
  }

  /** The simple name of an annotation. */
  static String simple(final AnnotationExpr annotation) {
    return annotation.getName().getIdentifier();
  }

  /** Whether a name starts with an upper-case letter, as type names do. */
  static boolean isUpper(final String name) {
    return Character.isUpperCase(name.charAt(0));
  }

  /** The first line of a node; every node of a parsed file has a position. */
  static Optional<Integer> line(final Node node) {
    return node.getBegin().map(position -> position.line);
  }
}
