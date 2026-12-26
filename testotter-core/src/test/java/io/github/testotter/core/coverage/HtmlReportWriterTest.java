package io.github.testotter.core.coverage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The HTML report of the refund fixture (LLD §11.5). */
class HtmlReportWriterTest {

  private static final String ROOT = "../../../../";
  private static final String REFUND_PAGE = "specs/payment/refund.md.html";

  @TempDir Path dir;

  static SortedMap<String, String> pages() {
    return HtmlReportWriter.render(
        CoberturaFixture.report(CoberturaFixture.specs("")),
        Map.of(
            CoberturaFixture.REFUND, CoberturaFixture.resource(CoberturaFixture.REFUND),
            CoberturaFixture.CHARGE, CoberturaFixture.resource(CoberturaFixture.CHARGE)),
        Map.of(
            CoberturaFixture.CLASS + "#full",
            "src/testotterTest/java/com/acme/payment/RefundServiceSpecTest.java"),
        ROOT);
  }

  @Test
  void theReportHasAnIndexAndOnePagePerSpec() {
    assertThat(pages().keySet())
        .containsExactly(HtmlReportWriter.INDEX, "specs/disputes/chargeback.md.html", REFUND_PAGE);
  }

  @Test
  void theIndexMatchesTheSnapshot() {
    assertThat(pages().get(HtmlReportWriter.INDEX))
        .isEqualTo(CoberturaFixture.resource("../golden/coverage/html/index.html"));
  }

  @Test
  void theRefundPageMatchesTheSnapshot() {
    assertThat(pages().get(REFUND_PAGE))
        .isEqualTo(CoberturaFixture.resource("../golden/coverage/html/" + REFUND_PAGE));
  }

  @Test
  void pagesNeedNoNetworkAndNoScript() {
    assertThat(pages().values())
        .allSatisfy(page ->
            assertThat(page)
                .doesNotContain("://")
                .doesNotContainIgnoringCase("<script")
                .doesNotContainIgnoringCase("<link")
                .doesNotContain(" src=")
                .contains("<style>"));
  }

  @Test
  void linksAreRelativeToEachPage() {
    final String refund = pages().get(REFUND_PAGE);

    assertThat(refund)
        .contains("<a href=\"../../index.html\">All specs</a>")
        .contains(
            "<a href=\"../../../../../../src/testotterTest/java/com/acme/payment/"
                + "RefundServiceSpecTest.java\">")
        .contains("com.acme.payment.RefundServiceSpecTest#late</span>");
    assertThat(pages().get(HtmlReportWriter.INDEX))
        .contains("<a href=\"specs/payment/refund.md.html\">specs/payment/refund.md</a>");
  }

  @Test
  void aSpecAtTheProjectRootLinksToTheIndexDirectly() {
    final CoverageReport report =
        new CoverageReport(
            List.of(
                new ClauseCoverage(
                    "a.md",
                    new io.github.testotter.model.ClauseId("REFUND-001"),
                    io.github.testotter.core.verify.VerifyState.MISSING_TEST,
                    List.of(),
                    java.util.Optional.empty(),
                    CoverageLevel.L0,
                    Map.of())));

    final String page =
        HtmlReportWriter.render(report, Map.of("a.md", "# A\n"), Map.of(), ROOT).get("a.md.html");

    assertThat(page).contains("<a href=\"index.html\">All specs</a>");
  }

  @Test
  void aSpecWithoutASourceIsRejected() {
    final CoverageReport report = CoberturaFixture.report(CoberturaFixture.specs(""));

    assertThatThrownBy(() -> HtmlReportWriter.render(report, Map.of(), Map.of(), ROOT))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("no source for spec " + CoberturaFixture.REFUND);
  }

  @Test
  void writeCreatesEveryPage() throws IOException {
    HtmlReportWriter.write(dir, pages());

    assertThat(Files.readString(dir.resolve(REFUND_PAGE), StandardCharsets.UTF_8))
        .isEqualTo(pages().get(REFUND_PAGE));
    assertThat(dir.resolve(HtmlReportWriter.INDEX)).exists();
  }
}
