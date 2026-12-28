package io.github.testotter.generate;

import io.github.testotter.core.spec.SpecDiscovery;
import io.github.testotter.core.spec.SpecParser;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.generate.plan.PlannedClause;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.ProjectLayout;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Copies fixture projects of the generation tests. */
public final class Fixtures {

  private Fixtures() {}

  /**
   * Copies the {@code refunds} fixture project into a directory.
   *
   * @param dir the target directory
   * @return the layout of the copy
   */
  public static ProjectLayout refunds(final Path dir) {
    final Path source;
    try {
      source = Path.of(Fixtures.class.getResource("/projects/refunds").toURI());
    } catch (URISyntaxException e) {
      throw new IllegalStateException(e);
    }
    try (Stream<Path> files = Files.walk(source)) {
      for (final Path file : files.toList()) {
        final Path target = dir.resolve(source.relativize(file).toString());
        if (Files.isDirectory(file)) {
          Files.createDirectories(target);
        } else {
          Files.copy(file, target);
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return layout(dir);
  }

  /**
   * The layout of a project with the default Testotter source sets.
   *
   * @param dir the project directory
   * @return the layout
   */
  public static ProjectLayout layout(final Path dir) {
    return new ProjectLayout(
        dir,
        List.of(dir.resolve("src/main/java")),
        List.of(dir.resolve("src/testotterSupport/java")),
        List.of(
            dir.resolve("src/testotterTest/java"),
            dir.resolve("src/testotterIntegrationTest/java")),
        List.of(dir.resolve("src/test/java")),
        List.of(),
        List.of());
  }

  /**
   * Parses the spec {@code specs/refund.md} of a fixture copy.
   *
   * @param dir the project directory
   * @return the spec
   */
  public static Spec refundSpec(final Path dir) {
    try {
      return SpecParser.parse(SpecDiscovery.find(dir, SpecDiscovery.DEFAULT_GLOBS).get(0))
          .spec()
          .orElseThrow();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * A unit for the refund spec of a fixture copy that targets every clause as {@code MISSING_TEST}.
   *
   * @param dir the project directory
   * @param existingClass the managed test class, if any
   * @return the unit
   */
  public static GenerationUnit refundUnit(final Path dir, final Optional<Path> existingClass) {
    final Spec spec = refundSpec(dir);
    return new GenerationUnit(
        "specs/refund.md",
        spec,
        spec.clauses().stream()
            .map(clause ->
                new PlannedClause(
                    clause, VerifyState.MISSING_TEST, Optional.empty(), Optional.empty()))
            .toList(),
        List.of(),
        List.of(),
        existingClass);
  }

  /** The managed test class of the fixture, relative to the project. */
  public static final Path MANAGED_CLASS =
      Path.of("src/testotterTest/java/com/acme/RefundSpecTest.java");
}
