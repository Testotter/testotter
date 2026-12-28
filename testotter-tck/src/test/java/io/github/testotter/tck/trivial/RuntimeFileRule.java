package io.github.testotter.tck.trivial;

import io.github.testotter.model.Level;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import io.github.testotter.tck.trivial.io.Disk;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/** Reads a file through a class of another package, which only the run time check finds. */
final class RuntimeFileRule extends ConfigurableRule {
  private final Path file;

  RuntimeFileRule(final Path file) {
    super("X-TEST-011", Set.of(Level.UNIT), List.of());
    this.file = file;
  }

  @Override
  public List<GuardrailViolation> check(
      final GeneratedFileView generated,
      final ClauseView clause,
      final EffectiveSteeringView steering) {
    Disk.read(file);
    return List.of();
  }
}
