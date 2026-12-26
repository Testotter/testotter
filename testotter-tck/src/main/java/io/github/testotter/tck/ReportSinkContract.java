package io.github.testotter.tck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import io.github.testotter.core.coverage.CoverageJson;
import io.github.testotter.core.coverage.CoverageReport;
import io.github.testotter.core.lint.LintReport;
import io.github.testotter.core.verify.VerifyJson;
import io.github.testotter.core.verify.VerifyPolicy;
import io.github.testotter.core.verify.VerifyReport;
import io.github.testotter.core.verify.VerifyResult;
import io.github.testotter.spi.report.ReportDocument;
import io.github.testotter.spi.report.ReportKind;
import io.github.testotter.spi.report.ReportSink;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Contract for a {@link ReportSink} (LLD §29): {@code accepts()} is declared, and {@code publish}
 * succeeds for a valid document of every accepted kind. A sink may throw on failure; the core
 * {@code ReportPublisher} logs the failure and keeps the outcome (§23.6).
 */
// The checks are public: they are API that extension projects inherit from another package.
@SuppressWarnings("PMD.JUnitJupiterTestShouldBePackagePrivate")
public abstract class ReportSinkContract extends ExtensionContract<ReportSink> {

  /** Creates the contract. */
  protected ReportSinkContract() {
    super();
  }

  /**
   * Returns the report sink under test.
   *
   * @return the report sink under test
   */
  @Override
  protected abstract ReportSink extension();

  /**
   * Returns a valid document of a kind, published by {@link #publishesEveryAcceptedKind}. Override
   * it to publish a richer document, for example one whose specs exist in a fixture project.
   *
   * @param kind the report kind
   * @return by default an empty report of that kind, as the core writes it
   */
  protected ReportDocument document(final ReportKind kind) {
    return new ReportDocument(
        switch (kind) {
          case LINT -> LintReport.toJson(List.of());
          case VERIFY ->
              VerifyJson.toJson(
                  VerifyReport.judge(
                      new VerifyResult(List.of(), List.of(), List.of()),
                      VerifyPolicy.defaults(),
                      Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)));
          case COVERAGE -> CoverageJson.toJson(new CoverageReport(List.of()));
          case GENERATE -> "{}\n"; // the generation report format follows with generate (T10)
        });
  }

  /** {@code accepts()} declares a set of kinds. */
  @Test
  public void acceptsDeclaresKinds() {
    assertThat(extension().accepts()).as("accepts()").isNotNull().doesNotContainNull();
  }

  /** Every accepted kind is published without an exception. */
  @Test
  public void publishesEveryAcceptedKind() {
    final ReportSink sink = extension();
    for (final ReportKind kind : sink.accepts()) {
      final ReportDocument document = document(kind);

      assertThatCode(() -> sink.publish(kind, document))
          .as("publish %s", kind)
          .doesNotThrowAnyException();
    }
  }
}
