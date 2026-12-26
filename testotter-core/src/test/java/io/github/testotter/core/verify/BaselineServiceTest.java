package io.github.testotter.core.verify;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.lock.Baseline;
import io.github.testotter.core.lock.BaselineService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Baseline creation and the verify states it leads to (LLD §11.2, §12.2, T4.3). */
class BaselineServiceTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-26T10:15:30.123Z"), ZoneOffset.UTC);

  private static VerifyProject projectWithOrphans() {
    final VerifyProject project = new VerifyProject();
    project.handWritten("com.acme.BTest#b", "src/test/java/com/acme/BTest.java", Optional.empty());
    project.handWritten("com.acme.ATest#a", "src/test/java/com/acme/ATest.java", Optional.empty());
    project.handWritten(
        "com.acme.ExemptTest#e", "src/test/java/com/acme/ExemptTest.java", Optional.of("smoke"));
    return project;
  }

  private static long orphansNew(final VerifyProject project) {
    return project.verify().tests().stream()
        .filter(verdict -> verdict.state() == VerifyState.ORPHAN_NEW)
        .count();
  }

  @Test
  void theBaselineHasTheHandWrittenTestsThatAreNotExempt() {
    final Baseline baseline = new BaselineService(CLOCK).create(projectWithOrphans().tests);

    assertThat(baseline.tests()).containsExactly("com.acme.ATest#a", "com.acme.BTest#b");
    assertThat(baseline.createdAt()).isEqualTo(Instant.parse("2026-12-26T10:15:30Z"));
  }

  @Test
  void verifyingRightAfterReportsNoNewOrphans() {
    final VerifyProject project = projectWithOrphans();
    project.hasBaseline = false;
    assertThat(orphansNew(project)).isEqualTo(2);

    project.hasBaseline = true;
    project.baseline.addAll(new BaselineService(CLOCK).create(project.tests).tests());

    assertThat(orphansNew(project)).isZero();
  }

  @Test
  void aHandWrittenTestAddedLaterIsTheOnlyNewOrphan() {
    final VerifyProject project = projectWithOrphans();
    project.baseline.addAll(new BaselineService(CLOCK).create(project.tests).tests());

    project.handWritten("com.acme.CTest#c", "src/test/java/com/acme/CTest.java", Optional.empty());

    assertThat(project.verify().tests())
        .filteredOn(verdict -> verdict.state() == VerifyState.ORPHAN_NEW)
        .extracting(TestVerdict::test)
        .containsExactly("com.acme.CTest#c");
  }

  @Test
  void aRemovedTestLetsTheBaselineShrink() {
    final VerifyProject project = projectWithOrphans();
    project.baseline.addAll(new BaselineService(CLOCK).create(project.tests).tests());

    project.tests.removeIf(test -> "com.acme.ATest#a".equals(test.id()));

    assertThat(project.verify().baselineCanShrink()).containsExactly("com.acme.ATest#a");
  }
}
