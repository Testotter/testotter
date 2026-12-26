package io.github.testotter.core.coverage;

import static io.github.testotter.core.coverage.CoberturaFixture.TIMESTAMP;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.Spec;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The Cobertura mapping (LLD §11.4). */
class CoberturaWriterTest {

  private static final Pattern BRANCH =
      Pattern.compile(
          "<line number=\"(\\d+)\" hits=\"\\d\" branch=\"true\" condition-coverage=\"([^\"]+)\"");

  @TempDir Path dir;

  private static String refundClass(final String xml) {
    return xml.substring(xml.indexOf("filename=\"" + CoberturaFixture.REFUND));
  }

  private static List<String> conditions(final String xml) {
    final List<String> conditions = new ArrayList<>();
    final Matcher matcher = BRANCH.matcher(xml);
    while (matcher.find()) {
      conditions.add(matcher.group(2));
    }
    return conditions;
  }

  private static List<Integer> branchLines(final String xml) {
    final List<Integer> lines = new ArrayList<>();
    final Matcher matcher = BRANCH.matcher(xml);
    while (matcher.find()) {
      lines.add(Integer.parseInt(matcher.group(1)));
    }
    return lines;
  }

  @Test
  void theOutputMatchesTheGoldenFile() {
    assertThat(CoberturaFixture.xml(""))
        .isEqualTo(CoberturaFixture.resource("../golden/coverage/cobertura.xml"));
  }

  @Test
  void theOutputIsValidAgainstTheCoberturaDtd() throws Exception {
    final String xml = CoberturaFixture.xml("");

    assertThat(xml).contains(CoberturaWriter.DOCTYPE);
    assertThat(CoberturaDtd.errors(xml)).isEmpty();
  }

  @Test
  void theDtdCheckRejectsAnInvalidDocument() throws Exception {
    final String invalid = CoberturaFixture.xml("").replace("<methods/>", "");

    assertThat(CoberturaDtd.errors(invalid)).isNotEmpty();
  }

  @Test
  void proseLinesAreOmitted() {
    final String xml = CoberturaFixture.xml("");

    final String refund = refundClass(xml);

    assertThat(refund).doesNotContain("<line number=\"9\" ").contains("<line number=\"10\" ");
  }

  @Test
  void thenLinesCarryConditionsFromTheAssertedSteps() {
    final String xml = CoberturaFixture.xml("");

    assertThat(branchLines(xml)).containsExactly(11, 13, 14, 19);
    assertThat(conditions(xml)).containsExactly("0% (0/1)", "100% (1/1)", "0% (0/1)", "0% (0/1)");
  }

  @Test
  void insertingLinesAboveAClauseKeepsItsConditions() {
    final String original = refundClass(CoberturaFixture.xml(""));
    final String shifted = refundClass(CoberturaFixture.xml("shifted/"));

    assertThat(conditions(shifted)).isEqualTo(conditions(original));
    assertThat(branchLines(shifted))
        .containsExactlyElementsOf(branchLines(original).stream().map(line -> line + 3).toList());
  }

  @Test
  void aSpecWithoutALockHasNoCoveredCondition() {
    final List<Spec> specs = CoberturaFixture.specs("");

    final String xml =
        CoberturaWriter.toXml(
            CoberturaFixture.report(specs, Set.of(), Map.of()), "/work/project", TIMESTAMP);

    assertThat(conditions(xml)).containsOnly("0% (0/1)");
  }
}
