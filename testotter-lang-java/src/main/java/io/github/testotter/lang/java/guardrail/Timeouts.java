package io.github.testotter.lang.java.guardrail;

import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MemberValuePair;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NormalAnnotationExpr;
import com.github.javaparser.ast.expr.SingleMemberAnnotationExpr;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Finds the timeout bounds of a file (G005, G012 {@code maxTimeoutSeconds}): {@code @Timeout},
 * JUnit {@code assertTimeout*}, and the Awaitility and Mockito {@code atMost}, {@code timeout},
 * {@code waitAtMost} and {@code setDefaultTimeout}. Only literal bounds can be verified.
 */
final class Timeouts {

  /** Awaitility and Mockito bound methods. */
  private static final Set<String> WAIT_BOUNDS =
      Set.of("atMost", "timeout", "waitAtMost", "setDefaultTimeout");

  /** JUnit bound methods; the first argument is a {@code Duration}. */
  private static final Set<String> JUNIT_BOUNDS =
      Set.of("assertTimeout", "assertTimeoutPreemptively");

  private Timeouts() {}

  /**
   * A timeout bound.
   *
   * @param node where it is set
   * @param label the annotation or method that sets it, such as {@code @Timeout} or {@code atMost}
   * @param duration the bound, if it is a literal
   */
  record Bound(Node node, String label, Optional<Duration> duration) {}

  /** Returns the bounds of a file: annotations first, then calls, each in source order. */
  static List<Bound> of(final JavaFile java) {
    final List<Bound> bounds = new ArrayList<>();
    for (final AnnotationExpr annotation : java.unit().findAll(AnnotationExpr.class)) {
      if ("Timeout".equals(Ast.simple(annotation))) {
        annotationBound(annotation).ifPresent(bounds::add);
      }
    }
    for (final MethodCallExpr call : java.unit().findAll(MethodCallExpr.class)) {
      if (isBound(java, call)) {
        bounds.add(new Bound(call, call.getNameAsString(), callBound(call)));
      }
    }
    return bounds;
  }

  /** Whether a literal bound exceeds a limit in seconds. */
  static boolean exceeds(final Duration duration, final long seconds) {
    return duration.compareTo(Duration.ofSeconds(seconds)) > 0;
  }

  /** Describes a duration for a message, such as {@code 90 s} or {@code 1500 ms}. */
  static String describe(final Duration duration) {
    return duration.toMillis() % 1000 == 0
        ? duration.toSeconds() + " s"
        : duration.toMillis() + " ms";
  }

  private static Optional<Bound> annotationBound(final AnnotationExpr annotation) {
    Optional<Expression> value = Optional.empty();
    Optional<Expression> unit = Optional.empty();
    if (annotation instanceof SingleMemberAnnotationExpr single) {
      value = Optional.of(single.getMemberValue());
    } else if (annotation instanceof NormalAnnotationExpr normal) {
      for (final MemberValuePair pair : normal.getPairs()) {
        if ("value".equals(pair.getNameAsString())) {
          value = Optional.of(pair.getValue());
        } else if ("unit".equals(pair.getNameAsString())) {
          unit = Optional.of(pair.getValue());
        }
      }
    }
    if (value.isEmpty()) {
      return Optional.empty();
    }
    final Optional<TimeUnit> timeUnit =
        unit.isPresent() ? Durations.timeUnit(unit.get()) : Optional.of(TimeUnit.SECONDS);
    return Optional.of(new Bound(annotation, "@Timeout", Durations.amount(value.get(), timeUnit)));
  }

  private static boolean isBound(final JavaFile java, final MethodCallExpr call) {
    if (call.getArguments().isEmpty()) {
      return false;
    }
    final String name = call.getNameAsString();
    if (JUNIT_BOUNDS.contains(name)) {
      return java.owners(call).contains("org.junit.jupiter.api.Assertions");
    }
    return WAIT_BOUNDS.contains(name)
        && (java.owners(call).stream().anyMatch(Timeouts::waitLibrary) || awaitChain(java, call));
  }

  /** Whether a call continues a chain that starts with an Awaitility call, such as await(). */
  private static boolean awaitChain(final JavaFile java, final MethodCallExpr call) {
    MethodCallExpr root = call;
    while (root.getScope().filter(Expression::isMethodCallExpr).isPresent()) {
      root = root.getScope().get().asMethodCallExpr();
    }
    return java.owners(root).stream().anyMatch(Timeouts::waitLibrary);
  }

  private static boolean waitLibrary(final String owner) {
    return owner.startsWith("org.awaitility.") || owner.startsWith("org.mockito.");
  }

  private static Optional<Duration> callBound(final MethodCallExpr call) {
    final List<Expression> args = call.getArguments();
    if (JUNIT_BOUNDS.contains(call.getNameAsString())) {
      return Durations.of(args.get(0));
    }
    if (args.size() == 2) {
      return Durations.amount(args.get(0), Durations.timeUnit(args.get(1)));
    }
    if ("timeout".equals(call.getNameAsString()) && Durations.number(args.get(0)).isPresent()) {
      // Mockito's timeout(millis).
      return Durations.amount(args.get(0), Optional.of(TimeUnit.MILLISECONDS));
    }
    return Durations.of(args.get(0));
  }
}
