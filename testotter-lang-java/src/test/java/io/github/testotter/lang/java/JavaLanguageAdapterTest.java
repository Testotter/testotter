package io.github.testotter.lang.java;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import io.github.testotter.model.Level;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.SubjectModel;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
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
    assertThat(adapter.promptTemplate(Level.UNIT).text()).startsWith("<!-- Placeholder");
  }

  @Test
  void contextBodiesReturnsTheFullSource() throws IOException {
    final SubjectModel model =
        adapter.describeSubject(
            JavaFixture.spec(Level.UNIT, Optional.of("com.acme.RefundService"), true), layout);

    assertThat(model.canonicalText())
        .isEqualTo(
            Files.readString(
                    JavaFixture.fixtureMain().resolve("com/acme/RefundService.java"),
                    StandardCharsets.UTF_8)
                .replace("\r\n", "\n"));
    assertThat(model.hash()).isEqualTo(JavaLanguageAdapter.sha256(model.canonicalText()));
  }

  @Test
  void aMissingOrUnknownSubjectFails() {
    final TestotterException none =
        catchThrowableOfType(
            TestotterException.class,
            () ->
                adapter.describeSubject(
                    JavaFixture.spec(Level.UNIT, Optional.empty(), false), layout));
    final TestotterException unknown =
        catchThrowableOfType(
            TestotterException.class,
            () ->
                adapter.describeSubject(
                    JavaFixture.unit("com.acme.RefundService.Missing"), layout));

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
            () -> adapter.describeSubject(JavaFixture.unit("com.acme.Broken"), layout));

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
                        adapter.describeSubject(
                            JavaFixture.unit("Locked"), JavaFixture.layout(dir)))
                .code())
        .isEqualTo("TOE-302");
  }

  @Test
  void laterCapabilitiesAreNotImplementedYet() {
    final Path file = Path.of("A.java");
    assertThatThrownBy(() ->
            adapter.describeSubject(
                JavaFixture.spec(Level.INTEGRATION, Optional.empty(), false), layout))
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> adapter.indexSupport(layout)).hasMessageContaining("T3.4");
    assertThatThrownBy(() -> adapter.discoverTests(layout)).hasMessageContaining("T3.3");
    assertThatThrownBy(() -> adapter.testHash(null)).hasMessageContaining("T3.4");
    assertThatThrownBy(() -> adapter.fixtureHash(file)).hasMessageContaining("T3.4");
    assertThatThrownBy(() -> adapter.planFile(JavaFixture.unit("Root")))
        .hasMessageContaining("T9.1");
    assertThatThrownBy(adapter::guardrailRules).hasMessageContaining("T9.4");
    assertThatThrownBy(() -> adapter.compile(List.of(), layout)).hasMessageContaining("T9.5");
    assertThatThrownBy(() -> adapter.run(List.of(), layout)).hasMessageContaining("T9.5");
  }
}
