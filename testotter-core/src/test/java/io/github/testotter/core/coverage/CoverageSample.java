package io.github.testotter.core.coverage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

/** The Cobertura fixture of this package, for the report sink tests in other packages. */
public final class CoverageSample {

  private CoverageSample() {}

  /**
   * Returns the fixture as {@code coverage.json}.
   *
   * @return the document
   */
  public static String json() {
    return CoverageJson.toJson(report());
  }

  /**
   * Returns the fixture report.
   *
   * @return the report
   */
  public static CoverageReport report() {
    return CoberturaFixture.report(CoberturaFixture.specs(""));
  }

  /**
   * Copies the fixture specs into a project directory.
   *
   * @param projectDir the project directory
   * @return the spec paths
   * @throws IOException if a file cannot be written
   */
  public static List<String> copySpecs(final Path projectDir) throws IOException {
    final List<String> specs = List.of(CoberturaFixture.REFUND, CoberturaFixture.CHARGE);
    for (final String spec : specs) {
      final Path file = projectDir.resolve(spec);
      Files.createDirectories(file.getParent());
      Files.writeString(file, CoberturaFixture.resource(spec), StandardCharsets.UTF_8);
    }
    return specs;
  }

  /**
   * Returns the Cobertura XML of the fixture.
   *
   * @param source the source directory
   * @param timestamp the timestamp
   * @return the XML
   */
  public static String cobertura(final String source, final Instant timestamp) {
    return CoberturaWriter.toXml(report(), source, timestamp);
  }

  /**
   * Returns the HTML pages of the fixture.
   *
   * @param projectRoot the project directory relative to the report directory
   * @return the pages
   */
  public static java.util.Map<String, String> html(final String projectRoot) {
    return HtmlReportWriter.render(
        report(),
        java.util.Map.of(
            CoberturaFixture.REFUND, CoberturaFixture.resource(CoberturaFixture.REFUND),
            CoberturaFixture.CHARGE, CoberturaFixture.resource(CoberturaFixture.CHARGE)),
        projectRoot);
  }
}
