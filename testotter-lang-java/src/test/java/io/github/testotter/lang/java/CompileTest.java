package io.github.testotter.lang.java;

import static io.github.testotter.lang.java.CompileRunFixture.currentJunit;
import static io.github.testotter.lang.java.CompileRunFixture.generated;
import static io.github.testotter.lang.java.CompileRunFixture.layout;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.lang.CompileError;
import io.github.testotter.spi.lang.CompileResult;
import io.github.testotter.spi.lang.ProjectLayout;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** In-process compilation of generated tests with the support sources (LLD §9.5). */
class CompileTest {

  private static final String CLASS_DIR = "build/testotter/generate/classes/com/acme/";

  private final JavaLanguageAdapter adapter = new JavaLanguageAdapter();

  @TempDir Path dir;

  private void support(final String file, final String... lines) throws IOException {
    final Path path = dir.resolve(CompileRunFixture.SUPPORT).resolve(file);
    Files.createDirectories(path.getParent());
    Files.writeString(path, String.join("\n", lines) + "\n", StandardCharsets.UTF_8);
  }

  @Test
  void compileErrorsAreMappedToFileAndLine() {
    final CompileResult result =
        adapter.compile(
            List.of(
                generated(
                    "com.acme.FooSpecTest",
                    "package com.acme;",
                    "",
                    "class FooSpecTest {",
                    "  void a() {",
                    "    Unknown value = null;",
                    "  }",
                    "  int b() {",
                    "    return \"text\";",
                    "  }",
                    "}")),
            layout(dir, currentJunit()));

    assertThat(result.success()).isFalse();
    final Path file = Path.of("src/testotterTest/java/com/acme/FooSpecTest.java");
    assertThat(result.errors()).extracting(CompileError::file).containsOnly(file);
    assertThat(result.errors()).extracting(CompileError::line).containsExactly(5, 8);
    assertThat(result.errors().get(0).message())
        .contains("cannot find symbol")
        .doesNotContain("\r");
    assertThat(result.errors().get(1).message()).contains("incompatible types");
  }

  @Test
  void validSourcesCompileIntoAnEmptiedOutputDirectory() throws IOException {
    final ProjectLayout layout = layout(dir, currentJunit());
    final Path stale = layout.outputDir().resolve("com/acme/old/Stale.class");
    Files.createDirectories(stale.getParent());
    Files.writeString(stale, "old", StandardCharsets.UTF_8);
    support(
        "com/acme/support/Money.java",
        "package com.acme.support;",
        "public final class Money {",
        "  @Deprecated public static int cents() { return 100; }",
        "}");

    final CompileResult result =
        adapter.compile(
            List.of(
                generated(
                    "com.acme.FooSpecTest",
                    "package com.acme;",
                    "import com.acme.support.Money;",
                    "import org.junit.jupiter.api.Test;",
                    "class FooSpecTest {",
                    "  @Test void cents() { org.junit.jupiter.api.Assertions.assertEquals(100,"
                        + " Money.cents()); }",
                    "}")),
            layout);

    assertThat(result.errors()).as("warnings are not errors").isEmpty();
    assertThat(dir.resolve(CLASS_DIR + "FooSpecTest.class")).isRegularFile();
    assertThat(dir.resolve(CLASS_DIR + "support/Money.class")).isRegularFile();
    assertThat(stale.getParent()).doesNotExist();
    assertThat(dir.resolve("src/testotterTest"))
        .as("generated files are not written")
        .doesNotExist();
  }

  @Test
  void errorsInSupportSourcesNameTheSupportFileAndAreSortedByFileAndLine() throws IOException {
    support("com/acme/support/B.java", "package com.acme.support;", "class B { x }");
    support("com/acme/support/A.java", "package com.acme.support;", "", "class A { y }");
    Files.writeString(dir.resolve(CompileRunFixture.SUPPORT).resolve("notes.txt"), "not java");

    final CompileResult result =
        adapter.compile(
            List.of(generated("com.acme.Z", "package com.acme;", "class Z { z }")),
            layout(dir, List.of()));

    final Path root = dir.resolve(CompileRunFixture.SUPPORT);
    assertThat(result.errors())
        .extracting(CompileError::file, CompileError::line)
        .startsWith(tuple(root.resolve("com/acme/support/A.java"), 3))
        .contains(tuple(root.resolve("com/acme/support/B.java"), 2))
        .endsWith(tuple(Path.of("src/testotterTest/java/com/acme/Z.java"), 2));
  }

  @Test
  void nothingToCompileSucceedsWithAnEmptyOutputDirectory() {
    final ProjectLayout layout = layout(dir, List.of());

    assertThat(adapter.compile(List.of(), layout).success()).isTrue();
    assertThat(layout.outputDir()).isEmptyDirectory();
  }

  @Test
  void anOutputDirectoryThatCannotBeCreatedFailsWithToe922() throws IOException {
    final Path file = Files.writeString(dir.resolve("build"), "", StandardCharsets.UTF_8);

    assertThatThrownBy(() -> adapter.compile(List.of(), layout(dir, List.of())))
        .isInstanceOfSatisfying(
            TestotterException.class, e -> assertThat(e.code()).isEqualTo("TOE-922"))
        .hasMessageContaining("build/testotter/generate/classes");
    assertThat(file).isRegularFile();
  }

  @Test
  void withoutASystemCompilerCompilationFailsWithToe920() {
    assertThatThrownBy(() -> SourceCompiler.of(null))
        .isInstanceOfSatisfying(
            TestotterException.class, e -> assertThat(e.code()).isEqualTo("TOE-920"));
  }

  @Test
  void aDiagnosticWithoutPositionHasLineZeroAndNewlineBreaks() {
    assertThat(SourceCompiler.error(new Unpositioned(), dir))
        .isEqualTo(new CompileError(dir, 0, "first\nsecond\nthird"));
  }

  /** A compiler diagnostic without source or position. */
  private static final class Unpositioned implements Diagnostic<JavaFileObject> {
    @Override
    public Kind getKind() {
      return Kind.ERROR;
    }

    @Override
    public JavaFileObject getSource() {
      return null;
    }

    @Override
    public long getPosition() {
      return NOPOS;
    }

    @Override
    public long getStartPosition() {
      return NOPOS;
    }

    @Override
    public long getEndPosition() {
      return NOPOS;
    }

    @Override
    public long getLineNumber() {
      return NOPOS;
    }

    @Override
    public long getColumnNumber() {
      return NOPOS;
    }

    @Override
    public String getCode() {
      return "compiler.err.test";
    }

    @Override
    public String getMessage(final Locale locale) {
      return "first\r\nsecond\rthird";
    }
  }
}
