package io.github.testotter.spi.lang;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The settings that {@link LanguageAdapter#planFile} derives default class names from (LLD §9.1).
 *
 * @param specRoots the spec roots of the project ({@code specs}, LLD §26.1), relative to the
 *     project directory with {@code /}
 * @param integrationPackage {@code generate.integrationPackage}: the package of the managed test
 *     classes of integration specs without {@code testClass}, if set
 */
public record FilePlanSettings(List<String> specRoots, Optional<String> integrationPackage) {

  /** Rejects missing components and copies the collections. */
  public FilePlanSettings {
    specRoots = List.copyOf(specRoots);
    Objects.requireNonNull(integrationPackage, "integrationPackage");
  }
}
