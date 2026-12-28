package io.github.testotter.lang.java;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import io.github.testotter.model.Level;
import io.github.testotter.model.Spec;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.lang.GeneratedFilePlan;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** {@code planFile} names the test class after {@code testClass} or the subject. */
class FilePlansTest {

  private final JavaLanguageAdapter adapter = new JavaLanguageAdapter();

  private static Spec withTestClass(final Spec spec, final String testClass) {
    return new Spec(
        spec.path(),
        spec.formatVersion(),
        spec.level(),
        spec.subject(),
        spec.driver(),
        spec.probes(),
        spec.steering(),
        spec.tags(),
        spec.environment(),
        spec.idPrefix(),
        Optional.of(testClass),
        spec.contextBodies(),
        spec.pending(),
        List.of());
  }

  @Test
  void aUnitSpecIsNamedAfterItsSubject() {
    assertThat(adapter.planFile(JavaSpecs.unit("com.acme.payment.RefundService")))
        .isEqualTo(
            new GeneratedFilePlan(
                Path.of("com/acme/payment/RefundServiceSpecTest.java"),
                "com.acme.payment.RefundServiceSpecTest"));
  }

  @Test
  void testClassOverridesTheName() {
    final Spec unit =
        withTestClass(JavaSpecs.unit("com.acme.RefundService"), "com.acme.RefundsTest");
    final Spec integration =
        withTestClass(
            JavaSpecs.integration(Optional.of("payments"), List.of()), "com.acme.it.PaymentsIT");

    assertThat(adapter.planFile(unit))
        .isEqualTo(
            new GeneratedFilePlan(Path.of("com/acme/RefundsTest.java"), "com.acme.RefundsTest"));
    assertThat(adapter.planFile(integration))
        .isEqualTo(
            new GeneratedFilePlan(
                Path.of("com/acme/it/PaymentsIT.java"), "com.acme.it.PaymentsIT"));
  }

  @Test
  void aUnitSpecWithoutSubjectIsToe301() {
    final TestotterException e =
        catchThrowableOfType(
            TestotterException.class,
            () -> adapter.planFile(JavaSpecs.spec(Level.UNIT, Optional.empty(), false)));

    assertThat(e.code()).isEqualTo("TOE-301");
  }

  @Test
  void anIntegrationSpecWithoutTestClassWaitsForT102() {
    assertThatThrownBy(
            () -> adapter.planFile(JavaSpecs.integration(Optional.of("payments"), List.of())))
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageContaining("T10.2");
  }
}
