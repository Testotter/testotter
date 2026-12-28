package io.github.testotter.lang.java.guardrail;

import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.FieldAccessExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * G010: the file references no production code beyond {@code allowedTypes} (the subject, or the
 * driver and probes, and the support types). Imports, type names and type-qualified names are
 * resolved from the imports only; the JDK, the test libraries and the types of the file itself are
 * always allowed. A simple name that may come from several packages is accepted if one of them is
 * allowed.
 */
final class G010KnownTypes extends JavaRule {

  /** Packages that are never production code. */
  private static final List<String> LIBRARIES =
      List.of(
          "java.",
          "javax.",
          "org.junit.",
          "org.opentest4j.",
          "org.assertj.",
          "org.mockito.",
          "org.awaitility.",
          "org.hamcrest.",
          "io.github.testotter.junit.");

  G010KnownTypes() {
    super("G010");
  }

  @Override
  List<GuardrailViolation> check(
      final JavaFile java,
      final GeneratedFileView file,
      final ClauseView clause,
      final EffectiveSteeringView steering) {
    // First reference of each unknown name, in source order.
    final Map<String, Node> unknown = new LinkedHashMap<>();
    final List<GuardrailViolation> violations = new ArrayList<>();
    checkImports(java, clause, unknown, violations);
    for (final ClassOrInterfaceType type : java.unit().findAll(ClassOrInterfaceType.class)) {
      if (!isScopeOfType(type)) {
        note(java, clause, typeName(java, type), type, unknown);
      }
    }
    for (final AnnotationExpr annotation : java.unit().findAll(AnnotationExpr.class)) {
      note(java, clause, chain(java, annotation.getNameAsString()), annotation, unknown);
    }
    for (final Node node : java.unit().findAll(Node.class, G010KnownTypes::isTypeScope)) {
      Ast.nameChain((Expression) node)
          .ifPresent(names -> note(java, clause, typePrefix(java, names), node, unknown));
    }
    unknown.forEach((name, node) ->
        violations.add(
            at(
                node,
                name
                    + " is not the subject, a driver, a probe or a support type; use only"
                    + " their API")));
    return violations;
  }

  private void checkImports(
      final JavaFile java,
      final ClauseView clause,
      final Map<String, Node> unknown,
      final List<GuardrailViolation> violations) {
    for (final ImportDeclaration imp : java.imports()) {
      final String name = imp.getNameAsString();
      if (imp.isAsterisk() && !imp.isStatic()) {
        if (!library(name + ".")) {
          violations.add(
              at(imp, "on-demand import of " + name + ".*; import the allowed types one by one"));
        }
      } else {
        final String type =
            imp.isStatic() && !imp.isAsterisk()
                ? imp.getName().getQualifier().map(Object::toString).orElse(name)
                : name;
        note(java, clause, Set.of(type), imp, unknown);
      }
    }
  }

  private static void note(
      final JavaFile java,
      final ClauseView clause,
      final Set<String> candidates,
      final Node node,
      final Map<String, Node> unknown) {
    if (!candidates.isEmpty()
        && candidates.stream().noneMatch(name -> allowed(java, clause, name))) {
      unknown.putIfAbsent(candidates.iterator().next(), node);
    }
  }

  private static boolean allowed(final JavaFile java, final ClauseView clause, final String name) {
    if (library(name)) {
      return true;
    }
    final String prefix = java.inPackage("");
    final boolean declared =
        name.startsWith(prefix)
            && java.declaresType(name.substring(prefix.length()).split("\\.", -1)[0]);
    return declared
        || clause.allowedTypes().stream()
            .anyMatch(type -> name.equals(type) || name.startsWith(type + "."));
  }

  private static boolean library(final String name) {
    return LIBRARIES.stream().anyMatch(name::startsWith);
  }

  /** A type that is the scope of another type, such as {@code Map} in {@code Map.Entry}. */
  // The same node, not an equal one: Node.equals compares structure.
  @SuppressWarnings("ReferenceEquality")
  private static boolean isScopeOfType(final ClassOrInterfaceType type) {
    return type.getParentNode()
        .filter(ClassOrInterfaceType.class::isInstance)
        .map(ClassOrInterfaceType.class::cast)
        .flatMap(ClassOrInterfaceType::getScope)
        .filter(scope -> scope == type)
        .isPresent();
  }

  /**
   * An outermost chain of names that may start with a type: the scope of a call, such as {@code
   * Money} in {@code Money.of(1)}, or a qualified name, such as {@code Limits.MAX}.
   */
  // The same node, not an equal one: Node.equals compares structure.
  @SuppressWarnings("ReferenceEquality")
  private static boolean isTypeScope(final Node node) {
    if (!(node instanceof Expression expression) || Ast.nameChain(expression).isEmpty()) {
      return false;
    }
    final Optional<Node> parent = node.getParentNode();
    if (parent.filter(FieldAccessExpr.class::isInstance).isPresent()) {
      return false;
    }
    final boolean callScope =
        parent
            .filter(p ->
                p instanceof MethodCallExpr call
                    && call.getScope().filter(scope -> scope == node).isPresent())
            .isPresent();
    return callScope || node instanceof FieldAccessExpr;
  }

  private static Set<String> typeName(final JavaFile java, final ClassOrInterfaceType type) {
    return chain(java, type.getNameWithScope());
  }

  private static Set<String> chain(final JavaFile java, final String dotted) {
    return typePrefix(java, Arrays.asList(dotted.split("\\.", -1)));
  }

  /**
   * Resolves a name chain to the type it starts with: an upper-case first name through the imports,
   * a qualified name up to its first upper-case name. A variable has no type.
   */
  private static Set<String> typePrefix(final JavaFile java, final List<String> names) {
    final String first = names.get(0);
    if (Ast.isUpper(first)) {
      return java.declaresVariable(first) ? Set.of() : java.typeCandidates(first);
    }
    if (java.declaresVariable(first)) {
      return Set.of();
    }
    for (int i = 1; i < names.size(); i++) {
      if (Ast.isUpper(names.get(i))) {
        return Set.of(String.join(".", names.subList(0, i + 1)));
      }
    }
    return Set.of();
  }
}
