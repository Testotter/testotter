package io.github.testotter.lang.java;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.Level;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** {@code subjectHash} reacts to the API, not to bodies or formatting (LLD §8, §9.4, T3.1). */
class SubjectHashTest {

  private static final String FILE = "com/acme/RefundService.java";

  @TempDir private Path dir;

  private String hashAfter(final String from, final String to, final boolean contextBodies)
      throws IOException {
    final Path main = JavaFixture.copyMain(dir);
    final Path file = main.resolve(FILE);
    final String text = Files.readString(file, StandardCharsets.UTF_8);
    assertThat(text).contains(from);
    Files.writeString(file, text.replace(from, to), StandardCharsets.UTF_8);
    return new JavaLanguageAdapter()
        .describeSubject(
            JavaFixture.spec(Level.UNIT, Optional.of("com.acme.RefundService"), contextBodies),
            JavaFixture.layout(main))
        .hash();
  }

  private String hash(final boolean contextBodies) throws IOException {
    return hashAfter("package", "package", contextBodies);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "throw new IllegalArgumentException();|throw new IllegalStateException();",
        "this.clock = clock; // keep it|this.clock = java.util.Objects.requireNonNull(clock);",
        "audit.add(message);|audit.clear();",
        "int packageCounter;|long packageCounter;",
        "     * Refunds part of a payment.|           * Refunds part of a payment.",
        "public void close() {|public void close()   {",
        "System.setProperty(\"x\", \"y\");|System.clearProperty(\"x\");"
      })
  void bodiesPrivateMembersAndFormattingDoNotChangeTheHash(final String from, final String to)
      throws IOException {
    assertThat(hashAfter(from, to, false)).isEqualTo(hash(false));
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "@Positive long amount|@Positive int amount",
        "throws IllegalStateException {|{",
        "protected abstract void hook();|public abstract void hook();",
        "Refunds part of a payment.|Refunds a payment.",
        "@Deprecated(since = \"2\")|@Deprecated(since = \"3\")",
        "WINDOW_DAYS = 30|WINDOW_DAYS = 31",
        "import java.util.List;|import java.util.Set;"
      })
  void signaturesJavadocAndAnnotationsChangeTheHash(final String from, final String to)
      throws IOException {
    assertThat(hashAfter(from, to, false)).isNotEqualTo(hash(false));
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {"audit.add(message);|audit.clear();"})
  void withContextBodiesTheFullSourceCounts(final String from, final String to) throws IOException {
    assertThat(hashAfter(from, to, true)).isNotEqualTo(hash(true));
  }
}
