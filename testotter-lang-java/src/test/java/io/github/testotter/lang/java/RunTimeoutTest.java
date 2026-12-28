package io.github.testotter.lang.java;

import static io.github.testotter.lang.java.CompileRunFixture.currentJunit;
import static io.github.testotter.lang.java.CompileRunFixture.generated;
import static io.github.testotter.lang.java.CompileRunFixture.layout;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.lang.GeneratedFile;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.TestOutcome;
import io.github.testotter.spi.lang.TestStatus;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The per-test timeout that {@link JavaLanguageAdapter#run} gets from its caller (LLD §9.5). */
class RunTimeoutTest {

  private static final GeneratedFile SLOW =
      generated(
          "com.acme.SlowSpecTest",
          "package com.acme;",
          "import org.junit.jupiter.api.Test;",
          "class SlowSpecTest {",
          "  @Test void slow() throws InterruptedException { Thread.sleep(60_000); }",
          "}");

  private final JavaLanguageAdapter adapter = new JavaLanguageAdapter();

  @TempDir Path dir;

  @Test
  void aTestThatRunsLongerThanTheTimeoutFails() {
    final ProjectLayout layout = layout(dir, currentJunit());
    assertThat(adapter.compile(List.of(SLOW), layout).errors()).isEmpty();

    final TestOutcome slow =
        adapter
            .run(List.of("com.acme.SlowSpecTest#slow"), layout, Duration.ofMillis(300))
            .outcomes()
            .get(0);

    assertThat(slow.status()).isEqualTo(TestStatus.FAILED);
    assertThat(slow.failureMessage().orElseThrow()).contains("timed out after 300 milliseconds");
  }
}
