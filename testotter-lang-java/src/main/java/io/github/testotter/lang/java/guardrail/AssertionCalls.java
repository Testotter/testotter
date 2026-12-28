package io.github.testotter.lang.java.guardrail;

import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.expr.MethodCallExpr;
import java.util.Set;

/** What counts as an assertion call (G003, G006), by method name. */
final class AssertionCalls {

  /** Assertion names that do not start with {@code assert}. */
  private static final Set<String> NAMES =
      Set.of(
          "fail",
          "verify",
          "verifyNoInteractions",
          "verifyNoMoreInteractions",
          "then",
          "until",
          "untilAsserted");

  private AssertionCalls() {}

  /** Whether a call asserts: AssertJ, JUnit, Mockito {@code verify}, Awaitility or BDD. */
  static boolean isAssertion(final MethodCallExpr call) {
    final String name = call.getNameAsString();
    return name.startsWith("assert") || NAMES.contains(name);
  }

  /** Whether a node contains an assertion call. */
  static boolean asserts(final Node node) {
    return node.findFirst(MethodCallExpr.class, AssertionCalls::isAssertion).isPresent();
  }
}
