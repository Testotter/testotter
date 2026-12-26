package io.github.testotter.core.coverage;

import static io.github.testotter.core.coverage.CoberturaFixture.TIMESTAMP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.Spec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Empty reports, names, escaping, errors and file output of the Cobertura writer. */
class CoberturaWriterDetailsTest {

  @TempDir Path dir;

  @Test
  void anL3ClauseIsCoveredLikeL2() {
    final List<Spec> specs = CoberturaFixture.specs("");
    final CoverageReport strong =
        CoberturaFixture.report(specs, Set.of(CoberturaFixture.CLASS + "#full"));

    assertThat(strong.clauses().getFirst().level()).isEqualTo(CoverageLevel.L3);
    assertThat(
            CoberturaWriter.toXml(
                strong, specs, CoberturaFixture.locks(), "/work/project", TIMESTAMP))
        .isEqualTo(CoberturaFixture.xml(""));
  }

  @Test
  void anEmptyReportIsFullyCoveredAndValid() throws Exception {
    final String xml =
        CoberturaWriter.toXml(new CoverageReport(List.of()), List.of(), Map.of(), "a&b", TIMESTAMP);

    assertThat(xml)
        .contains("line-rate=\"1.0\" branch-rate=\"1.0\" lines-covered=\"0\" lines-valid=\"0\"")
        .contains("<source>a&amp;b</source>")
        .contains("<packages>\n  </packages>");
    assertThat(CoberturaDtd.errors(xml)).isEmpty();
  }

  @Test
  void aClauseMissingFromTheSpecsIsRejected() {
    final CoverageReport report = CoberturaFixture.report(CoberturaFixture.specs(""));
    final List<Spec> refundOnly = List.of(CoberturaFixture.spec("", CoberturaFixture.REFUND));

    assertThatThrownBy(
            () -> CoberturaWriter.toXml(report, refundOnly, Map.of(), "/work", TIMESTAMP))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("no clause CHARGE-001 in spec specs/disputes/chargeback.md");
  }

  @Test
  void specPathsMapToPackagesAndClasses() {
    assertThat(CoberturaWriter.packageName("specs/payment/refund.md")).isEqualTo("specs.payment");
    assertThat(CoberturaWriter.packageName("refund.md")).isEmpty();
    assertThat(CoberturaWriter.className("specs/payment/refund.md")).isEqualTo("refund");
    assertThat(CoberturaWriter.className("specs/payment/refund.txt")).isEqualTo("refund.txt");
    assertThat(XmlText.escape("<a href=\"x\">&</a>"))
        .isEqualTo("&lt;a href=&quot;x&quot;&gt;&amp;&lt;/a&gt;");
  }

  @Test
  void writeCreatesTheDirectories() throws IOException {
    final Path file = dir.resolve("build/testotter/coverage/cobertura.xml");

    CoberturaWriter.write(file, CoberturaFixture.xml(""));

    assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo(CoberturaFixture.xml(""));
  }
}
