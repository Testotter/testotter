package io.github.testotter.lang.java;

import io.github.testotter.model.Level;
import io.github.testotter.model.Spec;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/** Specs for the adapter tests. */
final class JavaSpecs {

  private JavaSpecs() {}

  static Spec spec(final Level level, final Optional<String> subject, final boolean contextBodies) {
    return new Spec(
        Path.of("specs/refund.md"),
        1,
        level,
        subject,
        Optional.empty(),
        List.of(),
        List.of(),
        List.of(),
        List.of(),
        Optional.empty(),
        Optional.empty(),
        Optional.empty(),
        contextBodies,
        Optional.empty(),
        List.of());
  }

  static Spec integration(final Optional<String> driver, final List<String> probes) {
    return integration("specs/payments.md", driver, probes, List.of());
  }

  static Spec integration(
      final String path,
      final Optional<String> driver,
      final List<String> probes,
      final List<String> fixtures) {
    return new Spec(
        Path.of(path),
        1,
        Level.INTEGRATION,
        Optional.empty(),
        driver,
        probes,
        fixtures,
        List.of(),
        List.of(),
        Optional.empty(),
        Optional.empty(),
        Optional.empty(),
        false,
        Optional.empty(),
        List.of());
  }

  static Spec unit(final String subject) {
    return spec(Level.UNIT, Optional.of(subject), false);
  }
}
