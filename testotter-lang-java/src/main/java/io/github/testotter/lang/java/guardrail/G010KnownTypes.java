package io.github.testotter.lang.java.guardrail;

import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.Node;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * G010: the file references no production code beyond {@code allowedTypes} (the subject, or the
 * driver and probes, and the support types). Imports, type names and type-qualified names are
 * resolved from the imports only; the JDK, the test libraries and the types of the file itself are
 * always allowed. A simple name that may come from several packages is accepted if one of them is
 * allowed.
 */
final class G010KnownTypes extends JavaRule {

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
    TypeReferences.visit(java, (candidates, node) -> note(java, clause, candidates, node, unknown));
    unknown.forEach((name, node) ->
        violations.add(
            at(
                node,
                name
                    + " is not the subject, a driver, a probe, a fixtures class, a support type or a type their API uses; use only"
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
        if (!TypeReferences.library(name + ".")) {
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
    return TypeReferences.library(name)
        || TypeReferences.declared(java, name)
        || clause.allowedTypes().stream()
            .anyMatch(type -> name.equals(type) || name.startsWith(type + "."));
  }
}
