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
 * @param file the spec file: path, text and front matter
 * @param clauses the clauses in file order
 * @param unidentifiedHeadings level-2 headings without a clause ID
 * @param markerErrors malformed, unknown or repeated markers
 */
public record ParsedSpec(
    SpecFile file,
    List<Clause> clauses,
    List<UnidentifiedHeading> unidentifiedHeadings,
    List<MarkerError> markerErrors) {

  /** Rejects missing components and copies the lists. */
  public ParsedSpec {
    Objects.requireNonNull(file, "file");
    clauses = List.copyOf(clauses);
    unidentifiedHeadings = List.copyOf(unidentifiedHeadings);
    markerErrors = List.copyOf(markerErrors);
  }

  /**
   * Returns the repo-relative path with {@code /} separators.
   *
   * @return the spec path
   */
  public String path() {
    return file.path();
  }

  /**
   * Returns the front matter result.
   *
   * @return the parsed or invalid front matter
   */
  public FrontMatterResult frontMatter() {
    return file.frontMatter();
  }

  /**
   * Returns the spec if the front matter is valid.
   *
   * @return the spec, or empty if the front matter has errors
   */
  public Optional<Spec> spec() {
    if (!(file.frontMatter() instanceof FrontMatterResult.Parsed parsed)) {
      return Optional.empty();
    }
    final FrontMatter values = parsed.frontMatter();
    return Optional.of(
        new Spec(
            Path.of(file.path()),
            values.formatVersion(),
            values.level(),
            values.subject(),
            values.driver(),
            values.probes(),
            values.fixtures(),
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
