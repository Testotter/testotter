package io.github.testotter.lang.java.guardrail;

import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.FieldAccessExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * The type references of a file, resolved from its imports only (LLD §10.4): type names, annotation
 * names and type-qualified names (call scopes and field accesses). Shared by G010 and {@link
 * ReferencedTypes}.
 */
final class TypeReferences {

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

  private TypeReferences() {}

  /**
   * Calls {@code sink} with the candidate names of every type reference, in source order: first
   * type names, then annotation names, then type-qualified names. A reference without candidates (a
   * variable) is skipped.
   */
  static void visit(final JavaFile java, final BiConsumer<Set<String>, Node> sink) {
    for (final ClassOrInterfaceType type : java.unit().findAll(ClassOrInterfaceType.class)) {
      if (!isScopeOfType(type)) {
        report(chain(java, type.getNameWithScope()), type, sink);
      }
    }
    for (final AnnotationExpr annotation : java.unit().findAll(AnnotationExpr.class)) {
      report(chain(java, annotation.getNameAsString()), annotation, sink);
    }
    for (final Node node : java.unit().findAll(Node.class, TypeReferences::isTypeScope)) {
      Ast.nameChain((Expression) node)
          .ifPresent(names -> report(typePrefix(java, names), node, sink));
    }
  }

  private static void report(
      final Set<String> candidates, final Node node, final BiConsumer<Set<String>, Node> sink) {
    if (!candidates.isEmpty()) {
      sink.accept(candidates, node);
    }
  }

  /** Whether a name is in the JDK or a test library. */
  static boolean library(final String name) {
    return LIBRARIES.stream().anyMatch(name::startsWith);
  }

  /** Whether a name is a type declared in the file, or a member of one. */
  static boolean declared(final JavaFile java, final String name) {
    final String prefix = java.inPackage("");
    return name.startsWith(prefix)
        && java.declaresType(name.substring(prefix.length()).split("\\.", -1)[0]);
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

  /** Resolves a dotted name, such as an annotation name, to the type it starts with. */
  static Set<String> chain(final JavaFile java, final String dotted) {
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
