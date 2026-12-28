package io.github.testotter.spi.guardrail;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Read-only view of a generated file (LLD §23.4). All paths are relative to the project directory.
 *
 * @param path the file the agent output targets
 * @param source the complete source text
 * @param plannedPath the file planned for the spec: {@code managedRoot} resolved with the path of
 *     {@code LanguageAdapter.planFile} (LLD §9.1); G001 compares it with {@code path}
 * @param managedRoot the managed test source root of the spec's level
 */
public record GeneratedFileView(Path path, String source, Path plannedPath, Path managedRoot) {
  /** Rejects missing components. */
  public GeneratedFileView {
    Objects.requireNonNull(path, "path");
    Objects.requireNonNull(source, "source");
    Objects.requireNonNull(plannedPath, "plannedPath");
    Objects.requireNonNull(managedRoot, "managedRoot");
  }
}
