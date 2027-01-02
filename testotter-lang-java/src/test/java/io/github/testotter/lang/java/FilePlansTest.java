package io.github.testotter.lang.java;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import io.github.testotter.model.Level;
import io.github.testotter.model.Spec;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.lang.FilePlanSettings;
import io.github.testotter.spi.lang.GeneratedFilePlan;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * {@code planFile} names the test class after {@code testClass}, the subject, or the integration
 * package and the spec path.
 */
class FilePlansTest {

  private static final FilePlanSettings NONE =
      new FilePlanSettings(List.of("specs"), Optional.empty());
  private static final FilePlanSettings INTEG =
      new FilePlanSettings(
          List.of("docs", "specs/", "specs/deep"), Optional.of("org.myservice.integ"));

  private final JavaLanguageAdapter adapter = new JavaLanguageAdapter();

  private static Spec integrationAt(final String path) {
    return JavaSpecs.integration(path, Optional.of("payments"), List.of(), List.of());
  }

  private TestotterException planError(final Spec spec, final FilePlanSettings settings) {
    return catchThrowableOfType(TestotterException.class, () -> adapter.planFile(spec, settings));
  }

  private static Spec withTestClass(final Spec spec, final String testClass) {
    return new Spec(
        spec.path(),
        spec.formatVersion(),
        spec.level(),
        spec.subject(),
        spec.driver(),
        spec.probes(),
        spec.fixtures(),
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
    assertThat(adapter.planFile(JavaSpecs.unit("com.acme.payment.RefundService"), INTEG))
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

    assertThat(adapter.planFile(unit, NONE))
        .isEqualTo(
            new GeneratedFilePlan(Path.of("com/acme/RefundsTest.java"), "com.acme.RefundsTest"));
    assertThat(adapter.planFile(integration, NONE))
        .isEqualTo(
            new GeneratedFilePlan(
                Path.of("com/acme/it/PaymentsIT.java"), "com.acme.it.PaymentsIT"));
  }

  @Test
  void aUnitSpecWithoutSubjectIsToe301() {
    final TestotterException e =
        catchThrowableOfType(
            TestotterException.class,
            () -> adapter.planFile(JavaSpecs.spec(Level.UNIT, Optional.empty(), false), INTEG));

    assertThat(e.code()).isEqualTo("TOE-301");
  }

  @Test
  void anIntegrationSpecIsNamedAfterTheIntegrationPackageAndItsPath() {
    assertThat(adapter.planFile(integrationAt("specs/shipments/shipment-api.md"), INTEG))
        .isEqualTo(
            new GeneratedFilePlan(
                Path.of("org/myservice/integ/shipments/ShipmentApiSpecTest.java"),
                "org.myservice.integ.shipments.ShipmentApiSpecTest"));
    assertThat(adapter.planFile(integrationAt("specs/refund_v2.md"), INTEG).className())
        .isEqualTo("org.myservice.integ.RefundV2SpecTest");
    assertThat(adapter.planFile(integrationAt("specs/deep/a/payments.md"), INTEG).className())
        .as("the longest root wins")
        .isEqualTo("org.myservice.integ.a.PaymentsSpecTest");
  }

  @Test
  void trailingSlashesOfASpecRootAreIgnored() {
    final FilePlanSettings roots =
        new FilePlanSettings(List.of("/", "specs\\\\"), Optional.of("org.myservice.integ"));

    assertThat(
            adapter.planFile(integrationAt("specs/shipments/shipment-api.md"), roots).className())
        .isEqualTo("org.myservice.integ.shipments.ShipmentApiSpecTest");
  }

  @Test
  void anIntegrationSpecWithoutTestClassOrIntegrationPackageIsToe303() {
    final TestotterException e = planError(integrationAt("specs/payments.md"), NONE);

    assertThat(e.code()).isEqualTo("TOE-303");
    assertThat(e.getMessage())
        .isEqualTo(
            "integration spec specs/payments.md has no 'testClass' and"
                + " generate.integrationPackage is not set");
    assertThat(e.hint()).contains("testClass", "generate.integrationPackage", "TOL015");
  }

  @Test
  void namesThatGiveNoValidJavaClassAreToe303() {
    assertThat(planError(integrationAt("specs/my-dir/payments.md"), INTEG).getMessage())
        .isEqualTo(
            "the directory 'my-dir' of integration spec specs/my-dir/payments.md is not a valid"
                + " Java package name");
    assertThat(planError(integrationAt("specs/new/payments.md"), INTEG).getMessage())
        .contains("the directory 'new'");
    assertThat(planError(integrationAt("specs/v1.2/payments.md"), INTEG).getMessage())
        .contains("the directory 'v1.2'");
    assertThat(planError(integrationAt("specs/2fa.md"), INTEG).getMessage())
        .isEqualTo("the file name of integration spec specs/2fa.md gives no valid Java class name");
    assertThat(planError(integrationAt("specs/-.md"), INTEG).getMessage())
        .contains("gives no valid Java class name");
    assertThat(planError(integrationAt("other/payments.md"), INTEG).getMessage())
        .isEqualTo(
            "integration spec other/payments.md is not below a spec root [docs, specs/,"
                + " specs/deep]");
    assertThat(
            planError(
                    integrationAt("specs/payments.md"),
                    new FilePlanSettings(List.of("specs"), Optional.of("org.class.integ")))
                .getMessage())
        .isEqualTo(
            "generate.integrationPackage 'org.class.integ' is not a valid Java package name, so"
                + " integration spec specs/payments.md has no test class");
    assertThat(planError(integrationAt("specs/payments.md"), NONE).code()).isEqualTo("TOE-303");
  }
}
