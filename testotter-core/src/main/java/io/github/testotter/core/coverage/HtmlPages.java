package io.github.testotter.core.coverage;

import io.github.testotter.model.LineRole;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The pages of the HTML report (LLD §11.5). */
final class HtmlPages {

  private static final String CSS =
      """
      body{font-family:system-ui,sans-serif;margin:2em;color:#1f2328}
      h1{font-size:1.4em}
      table{border-collapse:collapse}
      .specs td,.specs th{border:1px solid #d0d7de;padding:.3em .6em;text-align:left}
      .source td{padding:0 .6em;vertical-align:top;white-space:pre-wrap}
      .source td.n{text-align:right;color:#57606a;border-left:.4em solid #eaeef2;user-select:none}
      .source tr.hit td.n{border-left-color:#2da44e;background:#dafbe1}
      .source tr.miss td.n{border-left-color:#cf222e;background:#ffebe9}
      .h1,.h2,.h3,.h4,.h5,.h6{font-weight:bold}
      .h1{font-size:1.3em}.h2{font-size:1.15em}
      .meta,.code,.table{font-family:ui-monospace,monospace;color:#57606a}
      .quote{color:#57606a;font-style:italic}
      .item::before{content:"\\2022  "}
      .badge{display:inline-block;margin-left:.5em;padding:0 .4em;border-radius:.6em;font-size:.8em;font-weight:normal;background:#eaeef2}
      .L0{background:#ffebe9}.L1{background:#fff8c5}.L2{background:#dafbe1}.L3{background:#2da44e;color:#fff}
      .tests{margin-left:.5em;font-size:.8em;font-weight:normal}
      """;

  private HtmlPages() {}

  static String index(final CoverageReport report, final Map<String, List<ClauseCoverage>> specs) {
    final XmlText html = head("Testotter coverage");
    html.line(0, "<h1>Testotter coverage</h1>");
    html.line(0, "<p>" + summary(report) + "</p>");
    html.line(0, "<table class=\"specs\">");
    html.line(
        1,
        "<tr><th>Spec</th><th>Clauses</th><th>L0</th><th>L1</th><th>L2</th><th>L3</th>"
            + "<th>Passing</th><th>Strong</th></tr>");
    specs.forEach((spec, clauses) -> {
      final CoverageReport part = new CoverageReport(clauses);
      html.line(
          1,
          "<tr><td><a href=\"%s\">%s</a></td><td>%d</td><td>%d</td><td>%d</td><td>%d</td>"
                  .formatted(
                      XmlText.escape(HtmlReportWriter.page(spec)),
                      XmlText.escape(spec),
                      clauses.size(),
                      part.count(CoverageLevel.L0),
                      part.count(CoverageLevel.L1),
                      part.count(CoverageLevel.L2))
              + "<td>%d</td><td>%s</td><td>%s</td></tr>"
                  .formatted(
                      part.count(CoverageLevel.L3),
                      percent(part.passingRatio()),
                      percent(part.strongRatio())));
    });
    html.line(0, "</table>");
    return tail(html);
  }

  static String spec(
      final String spec,
      final List<ClauseCoverage> clauses,
      final String source,
      final String reportRoot,
      final String projectRoot,
      final Map<String, String> testFiles) {
    final Map<Integer, String> hits = new HashMap<>();
    final Map<Integer, ClauseCoverage> headings = new HashMap<>();
    for (final ClauseCoverage clause : clauses) {
      final boolean covered = clause.level().passing();
      clause
          .lines()
          .forEach((line, role) -> {
            hits.put(line, covered ? "hit" : "miss");
            if (role == LineRole.HEADING) {
              headings.put(line, clause);
            }
          });
    }
    final XmlText html = head(spec + " \u2014 Testotter coverage");
    html.line(0, "<p><a href=\"" + reportRoot + HtmlReportWriter.INDEX + "\">All specs</a></p>");
    html.line(0, "<h1>" + XmlText.escape(spec) + "</h1>");
    html.line(0, "<p>" + summary(new CoverageReport(clauses)) + "</p>");
    html.line(0, "<table class=\"source\">");
    final List<MarkdownLines.Rendered> lines = MarkdownLines.render(source);
    for (int i = 0; i < lines.size(); i++) {
      final int number = i + 1;
      final MarkdownLines.Rendered line = lines.get(i);
      final String badges =
          headings.containsKey(number) ? badges(headings.get(number), projectRoot, testFiles) : "";
      html.line(
          1,
          "<tr class=\"%s\"><td class=\"n\">%d</td><td class=\"%s\">%s%s</td></tr>"
              .formatted(
                  hits.getOrDefault(number, "none"), number, line.css(), line.html(), badges));
    }
    html.line(0, "</table>");
    return tail(html);
  }

  private static String badges(
      final ClauseCoverage clause, final String projectRoot, final Map<String, String> testFiles) {
    final String level = clause.level().name();
    final String badges =
        "<span class=\"badge %s\">%s</span><span class=\"badge\">%s</span>"
            .formatted(level, level, clause.state().name());
    if (clause.tests().isEmpty()) {
      return badges;
    }
    final List<String> links = new ArrayList<>();
    for (final String test : clause.tests()) {
      final String file = testFiles.get(test);
      links.add(
          file == null
              ? XmlText.escape(test)
              : "<a href=\"%s\">%s</a>"
                  .formatted(XmlText.escape(projectRoot + file), XmlText.escape(test)));
    }
    return badges + "<span class=\"tests\">" + String.join(" ", links) + "</span>";
  }

  private static String summary(final CoverageReport report) {
    return "%d clauses \u00b7 L0 %d \u00b7 L1 %d \u00b7 L2 %d \u00b7 L3 %d \u00b7 passing %s \u00b7 strong %s"
        .formatted(
            report.clauses().size(),
            report.count(CoverageLevel.L0),
            report.count(CoverageLevel.L1),
            report.count(CoverageLevel.L2),
            report.count(CoverageLevel.L3),
            percent(report.passingRatio()),
            percent(report.strongRatio()));
  }

  private static String percent(final double ratio) {
    return String.format(Locale.ROOT, "%d%%", Math.round(ratio * 100));
  }

  private static XmlText head(final String title) {
    final XmlText html = new XmlText();
    html.line(0, "<!DOCTYPE html>");
    html.line(0, "<html lang=\"en\">");
    html.line(0, "<head>");
    html.line(0, "<meta charset=\"utf-8\">");
    html.line(0, "<title>" + XmlText.escape(title) + "</title>");
    html.line(0, "<style>");
    CSS.lines().forEach(rule -> html.line(0, rule));
    html.line(0, "</style>");
    html.line(0, "</head>");
    html.line(0, "<body>");
    return html;
  }

  private static String tail(final XmlText html) {
    html.line(0, "</body>");
    html.line(0, "</html>");
    return html.toString();
  }
}
