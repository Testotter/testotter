package io.github.testotter.lang.java;

import static io.github.testotter.lang.java.MergeTest.EXISTING;
import static io.github.testotter.lang.java.MergeTest.FIRST;
import static io.github.testotter.lang.java.MergeTest.NEW_SECOND;
import static io.github.testotter.lang.java.MergeTest.SECOND;
import static io.github.testotter.lang.java.MergeTest.SERVICE;
import static io.github.testotter.lang.java.MergeTest.generated;
import static io.github.testotter.lang.java.MergeTest.request;
import static org.assertj.core.api.Assertions.assertThat;

import com.google.googlejavaformat.java.FormatterException;
import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.lang.MergeResult;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Generated classes that cannot be merged, and a formatter that cannot run (LLD §10.6). */
class MergeProblemsTest {

  private final JavaLanguageAdapter adapter = new JavaLanguageAdapter();

  private static String broken(final String source) throws FormatterException {
    throw new FormatterException("broken");
  }

  private MergeResult merge(final String generated, final List<ClauseId> targets) {
    return adapter.merge(request(Optional.of(EXISTING), Optional.of(generated), targets));
  }

  @Test
  void aClassThatDoesNotParseIsAProblem() {
    final MergeResult result = merge("class {", List.of(SECOND));

    assertThat(result.problems()).singleElement().asString().startsWith("cannot parse ");
    assertThat(result.source()).isEmpty();
  }

  @Test
  void aMissingTargetMethodAndAnotherClassNameAreProblems() {
    final MergeResult result =
        merge(
            generated(SERVICE, NEW_SECOND).replace("class RefundSpecTest", "class OtherTest"),
            List.of(FIRST, SECOND));

    assertThat(result.problems())
        .containsExactly(
            "the class is com.acme.OtherTest; keep the managed class com.acme.RefundSpecTest",
            "the class has no test method with @TestotterClause(\"REFUND-001\")");
  }

  @Test
  void twoClauseMethodsWithOneNameAreAProblem() {
    final MergeResult result =
        merge(
            generated(
                SERVICE, NEW_SECOND.replace("noRefundAfterTheWindow", "fullRefundInsideTheWindow")),
            List.of(SECOND));

    assertThat(result.problems())
        .containsExactly(
            "the test methods of REFUND-001 and REFUND-002 are both named"
                + " fullRefundInsideTheWindow; give each clause its own method name");
  }

  @Test
  void aFormatterProblemIsAProblem() {
    final MergeResult result =
        new ClassMerger(new JavaFormatter(MergeProblemsTest::broken))
            .merge(
                request(
                    Optional.of(EXISTING),
                    Optional.of(generated(SERVICE, NEW_SECOND)),
                    List.of(SECOND)));

    assertThat(result.problems())
        .containsExactly("google-java-format cannot format the merged class: error: broken");
  }
}
