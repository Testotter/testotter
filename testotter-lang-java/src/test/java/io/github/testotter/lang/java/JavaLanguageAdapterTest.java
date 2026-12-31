package io.github.testotter.lang.java;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import io.github.testotter.model.Level;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.SubjectModel;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Optional;
import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Adapter registration, templates and subject errors (LLD §9.1, §9.4, T3.1). */
class JavaLanguageAdapterTest {

  private final JavaLanguageAdapter adapter = new JavaLanguageAdapter();
  private final ProjectLayout layout = JavaFixture.layout(JavaFixture.fixtureMain());

  @Test
  void isRegisteredForServiceLoader() {
    assertThat(ServiceLoader.load(LanguageAdapter.class))
        .extracting(LanguageAdapter::id)
        .containsExactly("java");
  }

  @Test
  void promptTemplatesHaveTheReleasedIds() {
    assertThat(adapter.promptTemplate(Level.UNIT).id()).isEqualTo("junit-unit@1");
    assertThat(adapter.promptTemplate(Level.INTEGRATION).id()).isEqualTo("junit-integration@1");
    assertThat(adapter.promptTemplate(Level.UNIT).text())
        .startsWith("<!-- Prompt template junit-unit@1")
        .contains("\n<!-- testotter:user -->\n");
    assertThat(adapter.promptTemplate(Level.INTEGRATION).text())
        .startsWith("<!-- Prompt template junit-integration@1")
        .contains("\n<!-- testotter:user -->\n", "{{subject}}", "fixtures");
  }

  @Test
  void contextBodiesReturnsTheFullSource() throws IOException {
    final SubjectModel model =
        adapter.describeSubject(
            JavaSpecs.spec(Level.UNIT, Optional.of("com.acme.RefundService"), true), layout);

    assertThat(model.canonicalText())
        .isEqualTo(
            Files.readString(
                    JavaFixture.fixtureMain().resolve("com/acme/RefundService.java"),
                    StandardCharsets.UTF_8)
                .replace("\r\n", "\n"));
    assertThat(model.hash()).isEqualTo(JavaLanguageAdapter.sha256(model.canonicalText()));
    assertThat(model.files())
        .containsExactly(
            Path.of(".")
                .toAbsolutePath()
                .normalize()
                .relativize(JavaFixture.fixtureMain().resolve("com/acme/RefundService.java")));
  }

  @Test
  void aMissingOrUnknownSubjectFails() {
    final TestotterException none =
        catchThrowableOfType(
            TestotterException.class,
            () ->
                adapter.describeSubject(
                    JavaSpecs.spec(Level.UNIT, Optional.empty(), false), layout));
    final TestotterException unknown =
        catchThrowableOfType(
            TestotterException.class,
            () ->
                adapter.describeSubject(JavaSpecs.unit("com.acme.RefundService.Missing"), layout));

    assertThat(none.code()).isEqualTo("TOE-301");
    assertThat(none).hasMessage(Path.of("specs/refund.md") + " has no 'subject'");
    assertThat(unknown.code()).isEqualTo("TOE-301");
    assertThat(unknown.hint()).contains("TOL005");
  }

  @Test
  void anUnparseableSubjectFails() {
    final TestotterException e =
        catchThrowableOfType(
            TestotterException.class,
            () -> adapter.describeSubject(JavaSpecs.unit("com.acme.Broken"), layout));

    assertThat(e.code()).isEqualTo("TOE-302");
    assertThat(e).hasMessageContaining("com/acme/Broken.java");
  }

  @Test
  void anUnreadableSubjectFails(@TempDir final Path dir) throws IOException {
    assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
    final Path file = Files.writeString(dir.resolve("Locked.java"), "class Locked {}");
    Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("---------"));
    assumeFalse(Files.isReadable(file), "running as a user that can read any file");

    assertThat(
            catchThrowableOfType(
                    TestotterException.class,
                    () ->
                        adapter.describeSubject(JavaSpecs.unit("Locked"), JavaFixture.layout(dir)))
                .code())
        .isEqualTo("TOE-302");
  }

  @Test
  void guardrailRulesAreTheBuiltInsG001ToG012() {
    assertThat(adapter.guardrailRules())
        .extracting(GuardrailRule::ruleId)
        .containsExactly(
            "G001", "G002", "G003", "G004", "G005", "G006", "G007", "G008", "G009", "G010", "G011",
            "G012");
  }
}
