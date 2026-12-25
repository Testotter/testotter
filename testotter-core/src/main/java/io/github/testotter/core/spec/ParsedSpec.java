package io.github.testotter.core.spec;

import io.github.testotter.model.Clause;
import io.github.testotter.model.Spec;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A parsed spec file: front matter, clauses and the problems lint reports.
 *
 * @param path repo-relative path with {@code /} separators
 * @param frontMatter the front matter result
 * @param clauses the clauses in file order
 * @param unidentifiedHeadings level-2 headings without a clause ID
 * @param markerErrors malformed, unknown or repeated markers
 */
public record ParsedSpec(
    String path,
    FrontMatterResult frontMatter,
    List<Clause> clauses,
    List<UnidentifiedHeading> unidentifiedHeadings,
    List<MarkerError> markerErrors) {

  /** Rejects missing components and copies the lists. */
  public ParsedSpec {
    Objects.requireNonNull(path, "path");
    Objects.requireNonNull(frontMatter, "frontMatter");
    clauses = List.copyOf(clauses);
    unidentifiedHeadings = List.copyOf(unidentifiedHeadings);
    markerErrors = List.copyOf(markerErrors);
  }

  /**
   * Returns the spec if the front matter is valid.
   *
   * @return the spec, or empty if the front matter has errors
   */
  public Optional<Spec> spec() {
    if (!(frontMatter instanceof FrontMatterResult.Parsed parsed)) {
      return Optional.empty();
    }
    final FrontMatter values = parsed.frontMatter();
    return Optional.of(
        new Spec(
            Path.of(path),
            values.formatVersion(),
            values.level(),
            values.subject(),
            values.driver(),
            values.probes(),
            values.steering(),
            values.tags(),
            values.environment(),
            values.idPrefix(),
            values.testClass(),
            values.contextBodies(),
            values.pending(),
            clauses));
  }
}
