package io.github.testotter.lang.java;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.SubjectModel;
import io.github.testotter.spi.lang.SupportIndex;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Support index and integration subjects (LLD §8, §10.2, T3.4). */
class SupportIndexTest {

  private final JavaLanguageAdapter adapter = new JavaLanguageAdapter();

  @TempDir private Path dir;

  private ProjectLayout layout;

  @BeforeEach
  void copyProject() throws IOException {
    layout = JavaFixture.copyProject(dir);
  }

  private static String golden(final String name) throws IOException {
    try (InputStream in = SupportIndexTest.class.getResourceAsStream("/golden/support/" + name)) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  @Test
  void indexHasAnnotatedTypesAndSupportPackageStatics() throws IOException {
    final SupportIndex index = adapter.indexSupport(layout);

    assertThat(index.canonicalText()).isEqualTo(golden("index.txt"));
    assertThat(index.hash()).isEqualTo(JavaLanguageAdapter.sha256(index.canonicalText()));
    assertThat(index.files())
        .containsExactly(
            supportFile("com/acme/support/LedgerProbe.java"),
            supportFile("com/acme/support/Money.java"),
            supportFile("com/acme/support/PaymentsDriver.java"),
            supportFile("com/acme/tools/Fixtures.java"));
  }

  private static Path supportFile(final String name) {
    return Path.of("src/testotterSupport/java/" + name);
  }

  @Test
  void bodiesDoNotChangeTheIndexAndSignaturesDo() throws IOException {
    final String before = adapter.indexSupport(layout).hash();
    final Path money = dir.resolve("src/testotterSupport/java/com/acme/support/Money.java");
    Files.writeString(
        money,
        Files.readString(money, StandardCharsets.UTF_8)
            .replace("return new BigDecimal(text);", "return BigDecimal.ONE;"),
        StandardCharsets.UTF_8);
    final String bodyChanged = adapter.indexSupport(layout).hash();
    Files.writeString(
        money,
        Files.readString(money, StandardCharsets.UTF_8)
            .replace("of(String text)", "of(CharSequence text)"),
        StandardCharsets.UTF_8);

    assertThat(bodyChanged).isEqualTo(before);
    assertThat(adapter.indexSupport(layout).hash()).isNotEqualTo(before);
  }

  @Test
  void noSupportSourcesGiveAnEmptyIndex() {
    final SupportIndex index = adapter.indexSupport(JavaFixture.layout(dir.resolve("absent")));

    assertThat(index.canonicalText()).isEmpty();
    assertThat(index.hash()).isEqualTo(JavaLanguageAdapter.sha256(""));
    assertThat(index.files()).isEmpty();
  }

  @Test
  void integrationSubjectIsTheDriverThenEachProbe() throws IOException {
    final SubjectModel subject =
        adapter.describeSubject(
            JavaSpecs.integration(Optional.of("payments"), List.of("ledger")), layout);

    assertThat(subject.canonicalText()).isEqualTo(golden("payments-ledger.txt"));
    assertThat(subject.hash()).isEqualTo(JavaLanguageAdapter.sha256(subject.canonicalText()));
    assertThat(subject.files())
        .containsExactly(
            supportFile("com/acme/support/PaymentsDriver.java"),
            supportFile("com/acme/support/LedgerProbe.java"));
  }

  @Test
  void aMissingOrUnknownDriverOrProbeFails() {
    assertThat(integrationFailure(Optional.empty(), List.of()))
        .hasMessage(
            "specs/payments.md has no 'driver'".replace("/", dir.getFileSystem().getSeparator()));
    assertThat(integrationFailure(Optional.of("http"), List.of()))
        .hasMessageContaining("driver http of");
    final TestotterException probe = integrationFailure(Optional.of("payments"), List.of("db"));
    assertThat(probe).hasMessageContaining("probe db of");
    assertThat(probe.code()).isEqualTo("TOE-301");
    assertThat(probe.hint()).contains("TOL006");
  }

  @Test
  void aDriverNameMustBeALiteral() throws IOException {
    Files.writeString(
        dir.resolve("src/testotterSupport/java/Named.java"),
        "@TestotterDriver(Names.HTTP) class Named {}",
        StandardCharsets.UTF_8);

    final TestotterException e =
        catchThrowableOfType(TestotterException.class, () -> adapter.indexSupport(layout));

    assertThat(e.code()).isEqualTo("TOE-302");
    assertThat(e).hasMessageContaining("@TestotterDriver at line 1 needs a string literal");
  }

  private TestotterException integrationFailure(
      final Optional<String> driver, final List<String> probes) {
    return catchThrowableOfType(
        TestotterException.class,
        () -> adapter.describeSubject(JavaSpecs.integration(driver, probes), layout));
  }
}
