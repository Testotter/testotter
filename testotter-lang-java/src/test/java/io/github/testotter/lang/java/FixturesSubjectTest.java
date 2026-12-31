package io.github.testotter.lang.java;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.SubjectModel;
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

/**
 * Fixtures classes and the referenced types of subjects and the support index (LLD §9.4, §10.2,
 * §23.10, T10.2).
 */
class FixturesSubjectTest {

  private final JavaLanguageAdapter adapter = new JavaLanguageAdapter();

  @TempDir private Path dir;

  private ProjectLayout layout;

  @BeforeEach
  void copyProject() throws IOException {
    layout = JavaFixture.copyProject(dir);
  }

  private static String golden(final String name) throws IOException {
    try (InputStream in =
        FixturesSubjectTest.class.getResourceAsStream("/golden/support/" + name)) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private static Path supportFile(final String name) {
    return Path.of("src/testotterSupport/java/" + name);
  }

  @Test
  void integrationSubjectEndsWithTheFullSourceOfEachFixturesClass() throws IOException {
    final Path data = dir.resolve("src/testotterSupport/java/com/acme/support/PaymentsData.java");
    final SubjectModel subject =
        adapter.describeSubject(
            JavaSpecs.integration(
                "specs/payments.md",
                Optional.of("payments"),
                List.of("ledger"),
                List.of("payments-data")),
            layout);

    assertThat(subject.canonicalText())
        .isEqualTo(
            golden("payments-ledger.txt") + "\n" + Files.readString(data, StandardCharsets.UTF_8));
    assertThat(subject.files())
        .containsExactly(
            supportFile("com/acme/support/PaymentsDriver.java"),
            supportFile("com/acme/support/LedgerProbe.java"),
            supportFile("com/acme/support/PaymentsData.java"));
  }

  @Test
  void aFixtureValueChangesTheSubjectHashButNotTheSupportIndex() throws IOException {
    final Path data = dir.resolve("src/testotterSupport/java/com/acme/support/PaymentsData.java");
    final String index = adapter.indexSupport(layout).hash();
    final String withFixtures = fixturesSubject().hash();
    final String without =
        adapter
            .describeSubject(JavaSpecs.integration(Optional.of("payments"), List.of()), layout)
            .hash();
    Files.writeString(
        data,
        Files.readString(data, StandardCharsets.UTF_8).replace("\"order-1\"", "\"order-2\""),
        StandardCharsets.UTF_8);

    assertThat(fixturesSubject().hash()).isNotEqualTo(withFixtures);
    assertThat(
            adapter
                .describeSubject(JavaSpecs.integration(Optional.of("payments"), List.of()), layout)
                .hash())
        .isEqualTo(without);
    assertThat(adapter.indexSupport(layout).hash()).isEqualTo(index);
  }

  private SubjectModel fixturesSubject() {
    return adapter.describeSubject(
        JavaSpecs.integration(
            "specs/payments.md", Optional.of("payments"), List.of(), List.of("payments-data")),
        layout);
  }

  @Test
  void unknownFixturesFailAndTheFirstOfTwoNamesakesWins() throws IOException {
    Files.writeString(
        dir.resolve("src/testotterSupport/java/com/acme/tools/Other.java"),
        "package com.acme.tools;\n\n@TestotterFixtures(\"payments-data\") class Other {}\n",
        StandardCharsets.UTF_8);

    final TestotterException e =
        catchThrowableOfType(
            TestotterException.class,
            () ->
                adapter.describeSubject(
                    JavaSpecs.integration(
                        "specs/payments.md", Optional.of("payments"), List.of(), List.of("cards")),
                    layout));

    assertThat(e.code()).isEqualTo("TOE-301");
    assertThat(e).hasMessageContaining("fixtures cards of");
    assertThat(e.hint()).contains("@TestotterFixtures");
    assertThat(fixturesSubject().files())
        .containsExactly(
            supportFile("com/acme/support/PaymentsDriver.java"),
            supportFile("com/acme/support/PaymentsData.java"));
  }

  @Test
  void aFixturesNameMustBeALiteral() throws IOException {
    Files.writeString(
        dir.resolve("src/testotterSupport/java/Named.java"),
        "@TestotterFixtures(Names.DATA) class Named {}",
        StandardCharsets.UTF_8);

    final TestotterException e =
        catchThrowableOfType(TestotterException.class, () -> adapter.indexSupport(layout));

    assertThat(e.code()).isEqualTo("TOE-302");
    assertThat(e).hasMessageContaining("@TestotterFixtures at line 1 needs a string literal");
  }

  @Test
  void subjectsAndTheIndexListTheTypesTheirTextRefersTo() throws IOException {
    Files.writeString(
        dir.resolve("src/testotterSupport/java/com/acme/support/OrdersDriver.java"),
        """
        package com.acme.support;

        import com.acme.orders.ApiResponse;
        import io.github.testotter.junit.TestotterDriver;
        import java.util.List;

        /** Drives orders. */
        @TestotterDriver("orders")
        public class OrdersDriver {

            /** Creates an order. */
            public ApiResponse<Order> create(List<Line> lines) {
                return null;
            }

            private com.acme.internal.Db db() {
                return null;
            }
        }
        """,
        StandardCharsets.UTF_8);

    final SubjectModel subject =
        adapter.describeSubject(JavaSpecs.integration(Optional.of("orders"), List.of()), layout);

    assertThat(subject.types())
        .containsExactly(
            "com.acme.orders.ApiResponse", "com.acme.support.Line", "com.acme.support.Order");
    assertThat(adapter.indexSupport(layout).types())
        .contains("com.acme.orders.ApiResponse", "com.acme.support.Order")
        .doesNotContain("com.acme.internal.Db", "java.util.List", "com.acme.support.OrdersDriver");
    assertThat(adapter.describeSubject(JavaSpecs.unit("com.acme.RefundService"), layout).types())
        .isEmpty();
  }
}
