package io.github.testotter.lang.java.guardrail;

import io.github.testotter.spi.guardrail.GuardrailRule;
import java.util.List;

/**
 * The built-in guardrail rules G001 to G012 of the Java adapter (LLD §10.4). The adapter returns
 * them from {@code guardrailRules()}; they are not registered with {@code ServiceLoader}, so they
 * always run and cannot be disabled (LLD §24).
 */
public final class JavaGuardrails {

  private JavaGuardrails() {}

  /**
   * Creates the built-in rules.
   *
   * @return new instances of G001 to G012, in rule order
   */
  public static List<GuardrailRule> rules() {
    return List.of(
        new G001PlannedFile(),
        new G002NoSkipping(),
        new G003NoSwallowedExceptions(),
        new G004NoThreadSleep(),
        new G005TimeoutBound(),
        new G006EveryTestAsserts(),
        new G007ClauseAnnotations(),
        new G008NoReflection(),
        new G009AssertedThenSteps(),
        new G010KnownTypes(),
        new G011GeneratedHeader(),
        new G012SteeringLints());
  }
}
