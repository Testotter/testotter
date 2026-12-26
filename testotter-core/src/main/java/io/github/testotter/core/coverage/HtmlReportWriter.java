package io.github.testotter.core.coverage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Writes the HTML coverage report under {@code build/testotter/coverage/html/} (LLD §11.5): {@code
 * index.html} and one self-contained page per spec, with inline CSS and no script or network
 * resource.
 */
public final class HtmlReportWriter {

  /** The index page, relative to the report directory. */
  public static final String INDEX = "index.html";

  private HtmlReportWriter() {}

  /**
   * Renders every page.
   *
   * @param report the coverage report
   * @param sources the source text of every spec of the report, by spec path
   * @param testFiles the repo-relative source file of each test, by test ID; a test without a file
   *     is shown without a link
   * @param projectRoot the project directory relative to the report directory, ending with {@code
   *     /}, for example {@code ../../../../}
   * @return the pages by path relative to the report directory: {@link #INDEX} and {@code <spec
   *     path>.html}
   * @throws IllegalArgumentException if a spec of the report has no source
   */
  public static SortedMap<String, String> render(
      final CoverageReport report,
      final Map<String, String> sources,
      final Map<String, String> testFiles,
      final String projectRoot) {
    final Map<String, List<ClauseCoverage>> specs = new LinkedHashMap<>();
    report.clauses().forEach(c -> specs.computeIfAbsent(c.spec(), s -> new ArrayList<>()).add(c));
    final SortedMap<String, String> pages = new TreeMap<>();
    pages.put(INDEX, HtmlPages.index(report, specs));
    specs.forEach((spec, clauses) -> {
      final String source = sources.get(spec);
      if (source == null) {
        throw new IllegalArgumentException("no source for spec " + spec);
      }
      final String root = "../".repeat(spec.split("/", -1).length - 1);
      pages.put(
          page(spec), HtmlPages.spec(spec, clauses, source, root, root + projectRoot, testFiles));
    });
    return Collections.unmodifiableSortedMap(pages);
  }

  /**
   * Writes rendered pages, creating directories.
   *
   * @param directory the report directory
   * @param pages the pages from {@link #render}
   * @throws IOException if a page cannot be written
   */
  public static void write(final Path directory, final Map<String, String> pages)
      throws IOException {
    for (final Map.Entry<String, String> page : pages.entrySet()) {
      final Path file = directory.resolve(page.getKey());
      Files.createDirectories(file.toAbsolutePath().getParent());
      Files.writeString(file, page.getValue(), StandardCharsets.UTF_8);
    }
  }

  /** The page of a spec, relative to the report directory. */
  static String page(final String spec) {
    return spec + ".html";
  }
}
