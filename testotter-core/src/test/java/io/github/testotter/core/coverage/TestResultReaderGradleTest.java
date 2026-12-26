package io.github.testotter.core.coverage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import io.github.testotter.spi.lang.TestStatus;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;

/** Reads the real Gradle output in {@code src/test/resources/results/gradle/}. */
class TestResultReaderGradleTest {

  private static final String REFUND = "com.acme.RefundSpecTest";
  private static final String WINDOW = "com.acme.WindowSpecTest";

  private static Path gradleOutput() throws URISyntaxException {
    return Path.of(
        Objects.requireNonNull(TestResultReaderGradleTest.class.getResource("/results/gradle"))
            .toURI());
  }

  @Test
  void realGradleOutputMapsEveryTestToItsMethod() throws URISyntaxException {
    final TestResults results = TestResultReader.read(List.of(gradleOutput()));

    assertThat(results.statuses())
        .containsExactly(
            entry(REFUND + "#allPass", TestStatus.PASSED),
            entry(REFUND + "#failingRefund", TestStatus.FAILED),
            entry(REFUND + "#fullRefund", TestStatus.PASSED),
            entry(REFUND + "#partialRefund", TestStatus.FAILED),
            entry(REFUND + "#repeated", TestStatus.PASSED),
            entry(REFUND + "#skippedRefund", TestStatus.SKIPPED),
            entry(REFUND + "$Window#insideWindow", TestStatus.PASSED),
            entry(WINDOW + "#assumptionAborts", TestStatus.SKIPPED),
            entry(WINDOW + "#dynamicWindows", TestStatus.FAILED));
    assertThat(results.missingDirectories()).isEmpty();
  }

  @Test
  void aDisplayNameDoesNotChangeTheTestId() throws URISyntaxException {
    final TestResults results = TestResultReader.read(List.of(gradleOutput()));

    assertThat(results.status(REFUND + "#fullRefund")).contains(TestStatus.PASSED);
  }

  @Test
  void oneFailingInvocationFailsTheParameterizedTest() throws URISyntaxException {
    final TestResults results = TestResultReader.read(List.of(gradleOutput()));

    assertThat(results.status(REFUND + "#partialRefund")).contains(TestStatus.FAILED);
    assertThat(results.status(REFUND + "#allPass")).contains(TestStatus.PASSED);
  }

  @Test
  void testsOfASkippedClassDidNotRun() throws URISyntaxException {
    final TestResults results = TestResultReader.read(List.of(gradleOutput()));

    assertThat(results.status("com.acme.DisabledSpecTest#never")).isEmpty();
  }
}
