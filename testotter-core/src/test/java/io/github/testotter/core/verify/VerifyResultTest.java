package io.github.testotter.core.verify;

import static io.github.testotter.core.verify.VerifyProject.CLASS;
import static io.github.testotter.core.verify.VerifyProject.ONE;
import static io.github.testotter.core.verify.VerifyProject.TWO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.ClauseId;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Shape and order of {@link VerifyResult} (LLD §12.2, §12.4, T4.1). */
class VerifyResultTest {

  @Test
  void verdictsFollowSpecAndDiscoveryOrder() {
    final VerifyProject project = new VerifyProject();
    project.handWritten("com.acme.BTest#b", "src/test/java/com/acme/BTest.java", Optional.empty());
    project.handWritten("com.acme.ATest#a", "src/test/java/com/acme/ATest.java", Optional.empty());
    project.managed(CLASS + "#extra", Optional.empty());

    final VerifyResult result = project.verify();

    assertThat(result.clauses()).extracting(ClauseVerdict::clause).containsExactly(ONE, TWO);
    assertThat(result.clauses().get(0).tests()).containsExactly(CLASS + "#first");
    assertThat(result.tests())
        .extracting(TestVerdict::test)
        .containsExactly("com.acme.BTest#b", "com.acme.ATest#a", CLASS + "#extra");
    assertThat(result.tests().get(2).managed()).isTrue();
    assertThat(result.tests().get(2).spec()).contains(VerifyProject.SPEC);
  }

  @Test
  void specsAreVerifiedByPath() {
    final VerifyProject project = new VerifyProject();
    final VerifyProject other = new VerifyProject();
    final CurrentSpec refund =
        new CurrentSpec(
            project.spec(Path.of(VerifyProject.SPEC)), project.clauseHashes, project.inputsHashes);
    final VerifyInput input = project.input();
    final VerifyInput twoSpecs =
        new VerifyInput(
            input.projectDir(),
            List.of(
                new CurrentSpec(
                    other.spec(Path.of("specs/b.md")), other.clauseHashes, other.inputsHashes),
                new CurrentSpec(
                    other.spec(Path.of("specs/a.md")), other.clauseHashes, other.inputsHashes),
                refund),
            input.locks(),
            input.baseline(),
            input.tests(),
            input.testHashes(),
            input.fixtureHashes(),
            input.orphanExcludes(),
            input.pendingEnabled());

    assertThat(Verifier.verify(twoSpecs).clauses())
        .extracting(ClauseVerdict::spec)
        .containsExactly(
            "specs/a.md",
            "specs/a.md",
            "specs/b.md",
            "specs/b.md",
            "specs/refund.md",
            "specs/refund.md");
  }

  @Test
  void duplicateTestsAreListed() {
    final VerifyProject project = new VerifyProject();
    project.managed(CLASS + "#again", Optional.of(ONE));

    assertThat(project.verify().clauses().get(0).tests())
        .containsExactly(CLASS + "#first", CLASS + "#again");
  }

  @Test
  void theOldTestOfAPendingRenameIsNotRemoved() {
    final VerifyProject project = new VerifyProject();
    project.clauses.remove(ONE);
    project.clause(
        VerifyProject.clause(new ClauseId("REFUND-003"), Optional.of(ONE), Optional.empty()));

    assertThat(Verdicts.testState(project.verify(), CLASS + "#first")).isEmpty();
  }

  @Test
  void activePendingIsReportedOnlyWhenEnabled() {
    final VerifyProject project = new VerifyProject();
    project.specPending = Optional.of(VerifyProject.PENDING);

    assertThat(project.verify().clauses().get(0).pending()).isEmpty();
    project.pendingEnabled = true;
    assertThat(project.verify().clauses().get(0).pending()).contains(VerifyProject.PENDING);
  }

  @Test
  void baselineEntriesWithoutATestCanShrink() {
    final VerifyProject project = new VerifyProject();
    project.handWritten("com.acme.ATest#a", "src/test/java/com/acme/ATest.java", Optional.empty());
    project.baseline.addAll(
        List.of("com.acme.ZTest#gone", "com.acme.ATest#a", "com.acme.BTest#gone"));

    assertThat(project.verify().baselineCanShrink())
        .containsExactly("com.acme.BTest#gone", "com.acme.ZTest#gone");
  }

  @Test
  void anInvalidExcludeGlobIsRejected() {
    final VerifyProject project = new VerifyProject();
    project.handWritten("com.acme.ATest#a", "src/test/java/com/acme/ATest.java", Optional.empty());
    project.excludes.add("/abs/**");

    assertThatThrownBy(project::verify).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void topLevelClassDropsNestedClassesAndTheMethod() {
    assertThat(Verifier.topLevelClass("a.Outer$Inner$Deep#m")).isEqualTo("a.Outer");
    assertThat(Verifier.topLevelClass("a.Outer#m")).isEqualTo("a.Outer");
  }

  @Test
  void currentSpecPathUsesSlashes() {
    assertThat(
            new CurrentSpec(
                    new VerifyProject().spec(Path.of(VerifyProject.SPEC)),
                    java.util.Map.of(),
                    java.util.Map.of())
                .path())
        .isEqualTo("specs/refund.md");
  }
}
