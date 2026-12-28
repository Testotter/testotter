package io.github.testotter.tck.trivial;

import io.github.testotter.model.Level;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.nio.file.Files;
import java.util.List;
import java.util.Set;

/** Reads a file through {@link Files}, which the static check finds. */
final class StaticFileRule extends ConfigurableRule {
  StaticFileRule() {
    super("X-TEST-010", Set.of(Level.UNIT), List.of());
  }

  @Override
  public List<GuardrailViolation> check(
      final GeneratedFileView file, final ClauseView clause, final EffectiveSteeringView steering) {
    return Files.exists(file.path()) ? List.of() : super.check(file, clause, steering);
  }
}
