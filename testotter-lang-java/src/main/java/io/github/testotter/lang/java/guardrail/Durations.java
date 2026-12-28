package io.github.testotter.lang.java.guardrail;

import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MethodCallExpr;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/** Reads literal durations: {@code Duration} factories, amounts with a unit, and units (G005). */
final class Durations {

  /** {@code Duration} factories with one amount. */
  private static final Map<String, ChronoUnit> FACTORIES =
      Map.of(
          "ofNanos", ChronoUnit.NANOS,
          "ofMillis", ChronoUnit.MILLIS,
          "ofSeconds", ChronoUnit.SECONDS,
          "ofMinutes", ChronoUnit.MINUTES,
          "ofHours", ChronoUnit.HOURS,
          "ofDays", ChronoUnit.DAYS);

  private Durations() {}

  static Optional<Duration> of(final Expression expression) {
    if (!expression.isMethodCallExpr()) {
      return Optional.empty();
    }
    final MethodCallExpr call = expression.asMethodCallExpr();
    final List<Expression> args = call.getArguments();
    final ChronoUnit unit = FACTORIES.get(call.getNameAsString());
    if (unit != null && args.size() == 1) {
      return number(args.get(0)).map(n -> Duration.of(n, unit));
    }
    if ("of".equals(call.getNameAsString()) && args.size() == 2) {
      final Optional<ChronoUnit> chrono = lastName(args.get(1)).flatMap(Durations::chronoUnit);
      return number(args.get(0)).flatMap(n -> chrono.map(c -> Duration.of(n, c)));
    }
    return Optional.empty();
  }

  static Optional<Duration> amount(final Expression value, final Optional<TimeUnit> unit) {
    return number(value).flatMap(n -> unit.map(u -> Duration.of(n, u.toChronoUnit())));
  }

  static Optional<Long> number(final Expression expression) {
    if (expression.isIntegerLiteralExpr()) {
      return Optional.of(expression.asIntegerLiteralExpr().asNumber().longValue());
    }
    if (expression.isLongLiteralExpr()) {
      return Optional.of(expression.asLongLiteralExpr().asNumber().longValue());
    }
    return Optional.empty();
  }

  static Optional<TimeUnit> timeUnit(final Expression expression) {
    return lastName(expression)
        .flatMap(name ->
            Arrays.stream(TimeUnit.values()).filter(u -> u.name().equals(name)).findFirst());
  }

  private static Optional<ChronoUnit> chronoUnit(final String name) {
    return FACTORIES.values().stream().filter(u -> u.name().equals(name)).findFirst();
  }

  private static Optional<String> lastName(final Expression expression) {
    return Ast.nameChain(expression).map(chain -> chain.get(chain.size() - 1));
  }
}
