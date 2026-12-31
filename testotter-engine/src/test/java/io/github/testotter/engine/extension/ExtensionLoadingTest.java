package io.github.testotter.engine.extension;

import static io.github.testotter.engine.extension.RegistryFixture.auditIds;
import static io.github.testotter.engine.extension.RegistryFixture.builtIn;
import static io.github.testotter.engine.extension.RegistryFixture.config;
import static io.github.testotter.engine.extension.RegistryFixture.external;
import static io.github.testotter.engine.extension.RegistryFixture.setup;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.engine.config.TestotterConfig;
import io.github.testotter.engine.extension.fixtures.AlphaAudit;
import io.github.testotter.engine.extension.fixtures.AlphaTwinAudit;
import io.github.testotter.engine.extension.fixtures.BetaAudit;
import io.github.testotter.engine.extension.fixtures.GammaAudit;
import io.github.testotter.engine.extension.fixtures.MultiExtension;
import io.github.testotter.engine.extension.fixtures.RecordingAuditSink;
import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.TestotterExtension;
import io.github.testotter.spi.audit.AuditSink;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExtensionLoadingTest {

  @TempDir Path dir;

  @Test
  void extensionsAreOrderedByOrderThenId() {
    final ExtensionRegistry registry =
        ExtensionRegistry.load(
            config(List.of(), List.of()),
            setup(builtIn(dir, AlphaAudit.class, GammaAudit.class, BetaAudit.class)));

    assertThat(auditIds(registry)).containsExactly("beta", "gamma", "alpha");
  }

  @Test
  void settingsArePassedToInit() {
    final AlphaAudit alpha = new AlphaAudit();
    final BetaAudit beta = new BetaAudit();
    final TestotterConfig.Extensions config =
        new TestotterConfig.Extensions(
            List.of(), List.of(), Map.of("alpha", Map.of("endpoint", "local")));

    ExtensionRegistry.load(config, setup(List.of(alpha, beta), Set.of()));

    assertThat(alpha.contexts())
        .containsExactly(new ExtensionContext("alpha", Map.of("endpoint", "local")));
    assertThat(beta.contexts()).containsExactly(new ExtensionContext("beta", Map.of()));
  }

  @Test
  void theProjectDirectoryIsPassedToInit() {
    final AlphaAudit alpha = new AlphaAudit();
    final ExtensionSetup setup =
        new ExtensionSetup(
            RegistryFixture.SPI_VERSION, List.of(alpha), Set.of(), List.of(), Optional.of(dir));

    ExtensionRegistry.load(config(List.of(), List.of()), setup);

    assertThat(alpha.contexts())
        .containsExactly(new ExtensionContext("alpha", Map.of(), Optional.of(dir)));
  }

  @Test
  void extensionOfTwoSpisIsInitialisedOnce() {
    final MultiExtension multi = new MultiExtension();

    final ExtensionRegistry registry =
        ExtensionRegistry.load(config(List.of(), List.of()), setup(List.of(multi), Set.of()));

    assertThat(registry.extensions(AuditSink.class)).containsExactly(multi);
    assertThat(registry.extensions(CredentialProvider.class)).containsExactly(multi);
    assertThat(multi.contexts()).hasSize(1);
  }

  @Test
  void providerFoundTwiceIsTakenOnceFromTheFirstSource() {
    final ExtensionRegistry registry =
        ExtensionRegistry.load(
            config(List.of(), List.of()),
            setup(
                builtIn(dir.resolve("a"), AlphaAudit.class),
                external(dir.resolve("b"), AlphaAudit.class)));

    assertThat(auditIds(registry)).containsExactly("alpha");
  }

  @Test
  void builtInsAndProvidersOfOneClassAreTakenOnce() {
    final ExtensionSetup setup =
        new ExtensionSetup(
            RegistryFixture.SPI_VERSION,
            List.of(new AlphaAudit(), new AlphaAudit()),
            Set.of(),
            List.of(builtIn(dir, AlphaAudit.class)));

    assertThat(auditIds(ExtensionRegistry.load(config(List.of(), List.of()), setup)))
        .containsExactly("alpha");
  }

  @Test
  void runningExtensionsWithOneIdAreAnError() {
    assertThatThrownBy(() ->
            ExtensionRegistry.load(
                config(List.of(), List.of()),
                setup(builtIn(dir, AlphaAudit.class, AlphaTwinAudit.class))))
        .hasFieldOrPropertyWithValue("code", "TOE-612")
        .hasMessage(
            "two AuditSink extensions have the ID alpha: %s and %s"
                .formatted(AlphaAudit.class.getName(), AlphaTwinAudit.class.getName()));
  }

  @Test
  void sameIdIsFineWhenOnlyOneRuns() {
    final ExtensionRegistry registry =
        ExtensionRegistry.load(
            config(List.of(), List.of()),
            setup(
                builtIn(dir.resolve("a"), AlphaAudit.class),
                external(dir.resolve("b"), AlphaTwinAudit.class)));

    assertThat(registry.extensions(AuditSink.class)).singleElement().isInstanceOf(AlphaAudit.class);
  }

  @Test
  void unknownSpiIsRejected() {
    final ExtensionRegistry registry =
        ExtensionRegistry.load(config(List.of(), List.of()), setup());

    assertThatThrownBy(() -> registry.extensions(TestotterExtension.class))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("not an extension SPI: " + TestotterExtension.class.getName());
  }

  @Test
  void recordingSinkIgnoresRecords() {
    final RecordingAuditSink sink = new AlphaAudit();
    sink.record(null);

    assertThat(sink.contexts()).isEmpty();
  }
}
