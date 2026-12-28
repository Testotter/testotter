package io.github.testotter.lang.java;

import static io.github.testotter.lang.java.CompileRunFixture.currentJunit;
import static io.github.testotter.lang.java.CompileRunFixture.generated;
import static io.github.testotter.lang.java.CompileRunFixture.layout;
import static io.github.testotter.lang.java.CompileRunFixture.oldestJunit;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.lang.GeneratedFile;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.TestOutcome;
import io.github.testotter.spi.lang.TestStatus;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** In-process test runs with the JUnit Platform of the user's class path (LLD §9.5). */
class RunTest {

  private static final String CLASS = "com.acme.FooSpecTest";

  /** Tests of every outcome; line 13 is the failing assertion. */
  private static final GeneratedFile TESTS =
      generated(
          CLASS,
          "package com.acme;",
          "import static org.junit.jupiter.api.Assertions.assertEquals;",
          "import org.junit.jupiter.api.Assumptions;",
          "import org.junit.jupiter.api.Disabled;",
          "import org.junit.jupiter.api.Nested;",
          "import org.junit.jupiter.api.Test;",
          "import org.junit.jupiter.params.ParameterizedTest;",
          "import org.junit.jupiter.params.provider.ValueSource;",
          "class FooSpecTest {",
          "  @Test void passes() { assertEquals(2, 1 + 1); }",
          "  @Test void fails() { deep(60); }",
          "  private static void deep(int n) {",
          "    if (n == 0) { assertEquals(3, 1 + 1, \"sum\"); } else { deep(n - 1); }",
          "  }",
          "  @Test void aborted() { Assumptions.assumeTrue(false, \"not here\"); }",
          "  @Disabled(\"later\") @Test void disabled() {}",
          "  @ParameterizedTest @ValueSource(ints = {1, 2, 3})",
          "  void oneInvocationFails(int n) { assertEquals(0, n % 2 == 0 ? 1 : 0); }",
          "  @ParameterizedTest @ValueSource(ints = {1, 2})",
          "  void oneInvocationAborted(int n) { Assumptions.assumeTrue(n == 1); }",
          "  void helper() {}",
          "  @Nested class Inner { @Test void nested() { assertEquals(1, 1); } }",
          "}");

  private static final GeneratedFile BROKEN_SETUP =
      generated(
          "com.acme.SetupSpecTest",
          "package com.acme;",
          "import org.junit.jupiter.api.BeforeAll;",
          "import org.junit.jupiter.api.Test;",
          "class SetupSpecTest {",
          "  @BeforeAll static void setUp() { throw new IllegalStateException(\"no database\",",
          "      new java.io.IOException(\"refused\")); }",
          "  @Test void first() {}",
          "}");

  private static final GeneratedFile DISABLED_CLASS =
      generated(
          "com.acme.DisabledSpecTest",
          "package com.acme;",
          "import org.junit.jupiter.api.Disabled;",
          "import org.junit.jupiter.api.Test;",
          "@Disabled class DisabledSpecTest {",
          "  @Test void first() {}",
          "}");

  private static final GeneratedFile CONFIG =
      generated(
          "com.acme.ConfigSpecTest",
          "package com.acme;",
          "import static org.junit.jupiter.api.Assertions.assertEquals;",
          "import org.junit.jupiter.api.Test;",
          "import org.junit.jupiter.api.extension.BeforeEachCallback;",
          "import org.junit.jupiter.api.extension.ExtendWith;",
          "import org.junit.jupiter.api.extension.ExtensionContext;",
          "@ExtendWith(ConfigSpecTest.Check.class)",
          "class ConfigSpecTest {",
          "  static class Check implements BeforeEachCallback {",
          "    @Override public void beforeEach(ExtensionContext context) {",
          "      assertEquals(\"7000 ms\",",
          "          context.getConfigurationParameter(\"junit.jupiter.execution.timeout.default\")",
          "              .orElse(null));",
          "      assertEquals(\"SEPARATE_THREAD\", context.getConfigurationParameter(",
          "          \"junit.jupiter.execution.timeout.thread.mode.default\").orElse(null));",
          "      assertEquals(ConfigSpecTest.class.getClassLoader(),",
          "          Thread.currentThread().getContextClassLoader());",
          "    }",
          "  }",
          "  @Test void configured() {}",
          "}");

  private static final Duration TIMEOUT = Duration.ofSeconds(7);

  private final JavaLanguageAdapter adapter = new JavaLanguageAdapter();

  @TempDir Path dir;

  private Map<String, TestOutcome> compileAndRun(
      final List<Path> junit, final List<GeneratedFile> files, final List<String> ids) {
    final ProjectLayout layout = layout(dir, junit);
    assertThat(adapter.compile(files, layout).errors()).isEmpty();
    final List<TestOutcome> outcomes = adapter.run(ids, layout, TIMEOUT).outcomes();
    assertThat(outcomes).extracting(TestOutcome::testId).containsExactlyElementsOf(ids);
    return outcomes.stream()
        .collect(Collectors.toMap(TestOutcome::testId, Function.identity(), (a, b) -> a));
  }

  private static String id(final String method) {
    return CLASS + "#" + method;
  }

  @Test
  void passingFailingAndSkippedTestsAreReported() {
    final List<String> ids =
        List.of(
            id("passes"),
            id("fails"),
            id("aborted"),
            id("disabled"),
            id("oneInvocationFails"),
            id("oneInvocationAborted"),
            CLASS + "$Inner#nested",
            id("passes"));

    final Map<String, TestOutcome> outcomes = compileAndRun(currentJunit(), List.of(TESTS), ids);

    assertThat(outcomes.get(id("passes")).status()).isEqualTo(TestStatus.PASSED);
    assertThat(outcomes.get(id("passes")).failureMessage()).isEmpty();
    assertThat(outcomes.get(id("passes")).stackTrace()).isEmpty();
    assertThat(outcomes.get(CLASS + "$Inner#nested").status()).isEqualTo(TestStatus.PASSED);
    final TestOutcome failed = outcomes.get(id("fails"));
    assertThat(failed.status()).isEqualTo(TestStatus.FAILED);
    assertThat(failed.failureMessage().orElseThrow())
        .startsWith("org.opentest4j.AssertionFailedError: sum ==> expected: <3> but was: <2>");
    assertThat(failed.stackTrace().orElseThrow())
        .startsWith("org.opentest4j.AssertionFailedError: sum")
        .contains("at com.acme.FooSpecTest.deep(FooSpecTest.java:13)")
        .doesNotContain("\r");
    assertThat(failed.stackTrace().orElseThrow().split("\n", -1)).hasSize(40);
    assertThat(outcomes.get(id("aborted")).status()).isEqualTo(TestStatus.SKIPPED);
    assertThat(outcomes.get(id("aborted")).failureMessage().orElseThrow()).contains("not here");
    assertThat(outcomes.get(id("disabled")).status()).isEqualTo(TestStatus.SKIPPED);
    assertThat(outcomes.get(id("oneInvocationFails")).status()).isEqualTo(TestStatus.FAILED);
    assertThat(outcomes.get(id("oneInvocationAborted")).status()).isEqualTo(TestStatus.SKIPPED);
  }

  @Test
  void unknownOrNonTestMethodsAndClassesFail() {
    final List<String> ids =
        List.of(id("helper"), id("missing"), "com.acme.Missing#test", "noMethod", "#x");

    final Map<String, TestOutcome> outcomes = compileAndRun(currentJunit(), List.of(TESTS), ids);

    assertThat(outcomes.values()).extracting(TestOutcome::status).containsOnly(TestStatus.FAILED);
    assertThat(outcomes.get(id("helper")).failureMessage())
        .contains("test did not run: " + id("helper"));
    assertThat(outcomes.get(id("missing")).failureMessage())
        .contains("test not found: " + id("missing"));
    assertThat(outcomes.get("com.acme.Missing#test").failureMessage())
        .contains("test not found: com.acme.Missing#test");
  }

  @Test
  void containerFailuresAndSkipsReachTheirTests() {
    final Map<String, TestOutcome> outcomes =
        compileAndRun(
            currentJunit(),
            List.of(BROKEN_SETUP, DISABLED_CLASS),
            List.of("com.acme.SetupSpecTest#first", "com.acme.DisabledSpecTest#first"));

    final TestOutcome setup = outcomes.get("com.acme.SetupSpecTest#first");
    assertThat(setup.status()).isEqualTo(TestStatus.FAILED);
    assertThat(setup.failureMessage()).contains("java.lang.IllegalStateException: no database");
    assertThat(setup.stackTrace().orElseThrow())
        .contains("\tat com.acme.SetupSpecTest.setUp(SetupSpecTest.java:")
        .contains("\nCaused by: java.io.IOException: refused\n\tat com.acme.SetupSpecTest.setUp(");
    assertThat(outcomes.get("com.acme.DisabledSpecTest#first").status())
        .isEqualTo(TestStatus.SKIPPED);
  }

  @Test
  void runsGetATimeoutOnASeparateThreadAndTheRunClassLoaderAsContext() {
    final ClassLoader context = Thread.currentThread().getContextClassLoader();

    final Map<String, TestOutcome> outcomes =
        compileAndRun(
            currentJunit(), List.of(CONFIG), List.of("com.acme.ConfigSpecTest#configured"));

    assertThat(outcomes.get("com.acme.ConfigSpecTest#configured").status())
        .isEqualTo(TestStatus.PASSED);
    assertThat(Thread.currentThread().getContextClassLoader()).isSameAs(context);
  }

  @Test
  void theOldestSupportedJunitRunsWithItsOwnLauncher() {
    final Map<String, TestOutcome> outcomes =
        compileAndRun(oldestJunit(), List.of(TESTS), List.of(id("passes"), id("fails")));

    assertThat(outcomes.get(id("passes")).status()).isEqualTo(TestStatus.PASSED);
    assertThat(outcomes.get(id("fails")).status()).isEqualTo(TestStatus.FAILED);
  }

  @Test
  void onlyMissingTestsNeedNoEngineRun() {
    final ProjectLayout layout = layout(dir, currentJunit());

    assertThat(adapter.run(List.of("com.acme.None#none"), layout, TIMEOUT).outcomes())
        .singleElement()
        .satisfies(
            o -> assertThat(o.failureMessage()).contains("test not found: com.acme.None#none"));
  }

  @Test
  void withoutTheLauncherOnTheRuntimeClassPathRunsFailWithToe921() {
    final ProjectLayout layout =
        layout(dir, currentJunit(), currentJunit(name -> !name.contains("launcher")));

    assertThatThrownBy(() -> adapter.run(List.of(id("passes")), layout, TIMEOUT))
        .isInstanceOfSatisfying(
            TestotterException.class, e -> assertThat(e.code()).isEqualTo("TOE-921"))
        .hasMessageContaining("LauncherFactory cannot be loaded");
  }

  @Test
  void aPlatformWithoutEngineFailsWithToe921() {
    final ProjectLayout layout =
        layout(dir, currentJunit(), currentJunit(name -> !name.startsWith("junit-jupiter")));
    assertThat(adapter.compile(List.of(TESTS), layout).success()).isTrue();

    assertThatThrownBy(() -> adapter.run(List.of(id("passes")), layout, TIMEOUT))
        .isInstanceOfSatisfying(
            TestotterException.class, e -> assertThat(e.code()).isEqualTo("TOE-921"))
        .hasMessageContaining("the JUnit Platform cannot run the generated tests");
  }
}
