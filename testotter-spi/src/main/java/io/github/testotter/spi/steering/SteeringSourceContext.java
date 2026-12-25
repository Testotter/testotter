package io.github.testotter.spi.steering;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Context for {@link SteeringSource#load} (LLD §23.5).
 *
 * @param projectDir the project directory
 */
public record SteeringSourceContext(Path projectDir) {
  /** Rejects missing components and copies the collections. */
  public SteeringSourceContext {
    Objects.requireNonNull(projectDir, "projectDir");
  }
}
