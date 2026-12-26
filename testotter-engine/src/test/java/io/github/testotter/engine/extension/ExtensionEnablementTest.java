package io.github.testotter.engine.extension;

import static io.github.testotter.engine.extension.RegistryFixture.auditIds;
import static io.github.testotter.engine.extension.RegistryFixture.builtIn;
import static io.github.testotter.engine.extension.RegistryFixture.config;
import static io.github.testotter.engine.extension.RegistryFixture.external;
import static io.github.testotter.engine.extension.RegistryFixture.setup;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.engine.extension.fixtures.AlphaAudit;
import io.github.testotter.engine.extension.fixtures.BetaAudit;
import io.github.testotter.engine.extension.fixtures.FailingAudit;
import io.github.testotter.engine.extension.fixtures.OldAudit;
import io.github.testotter.model.TestotterException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExtensionEnablementTest {

  @TempDir Path dir;

  @Test
  void externalExtensionThatIsNotEnabledNeverRuns() {
    // FailingAudit would fail init and OldAudit the compatibility check, if either ran.
    final ExtensionRegistry registry =
        ExtensionRegistry.load(
            config(List.of(), List.of()),
            setup(external(dir, AlphaAudit.class, FailingAudit.class, OldAudit.class)));

    assertThat(auditIds(registry)).isEmpty();
  }

  @Test
  void enabledExternalExtensionRuns() {
    final ExtensionRegistry registry =
        ExtensionRegistry.load(
            config(List.of("alpha"), List.of()),
            setup(external(dir, AlphaAudit.class, BetaAudit.class)));

    assertThat(auditIds(registry)).containsExactly("alpha");
  }

  @Test
  void builtInSourceRunsUnlessDisabled() {
    assertThat(
            auditIds(
                ExtensionRegistry.load(
                    config(List.of(), List.of()),
                    setup(builtIn(dir.resolve("a"), AlphaAudit.class, BetaAudit.class)))))
        .containsExactly("beta", "alpha");
    assertThat(
            auditIds(
                ExtensionRegistry.load(
                    config(List.of(), List.of("beta")),
                    setup(builtIn(dir.resolve("b"), AlphaAudit.class, BetaAudit.class)))))
        .containsExactly("alpha");
  }

  @Test
  void builtInInstanceRunsUnlessDisabled() {
    final AlphaAudit alpha = new AlphaAudit();

    assertThat(
            ExtensionRegistry.load(config(List.of(), List.of()), setup(List.of(alpha), Set.of()))
                .extensions(io.github.testotter.spi.audit.AuditSink.class))
        .containsExactly(alpha);
    assertThat(
            auditIds(
                ExtensionRegistry.load(
                    config(List.of(), List.of("alpha")),
                    setup(List.of(new AlphaAudit()), Set.of()))))
        .isEmpty();
  }

  @Test
  void enabledButMissingIsAConfigurationError() {
    assertThatThrownBy(() ->
            ExtensionRegistry.load(
                config(List.of("my-org-policy"), List.of()),
                setup(external(dir, AlphaAudit.class))))
        .isInstanceOf(TestotterException.class)
        .hasFieldOrPropertyWithValue("code", "TOE-611")
        .hasMessage("enabled extension my-org-policy is not on the extension class path");
  }

  @Test
  void enabledAndDisabledIsAConfigurationError() {
    assertThatThrownBy(
            () -> ExtensionRegistry.load(config(List.of("alpha"), List.of("alpha")), setup()))
        .hasFieldOrPropertyWithValue("code", "TOE-611")
        .hasMessage("extension alpha is both enabled and disabled");
  }

  @Test
  void mandatoryBuiltInCannotBeDisabled() {
    assertThatThrownBy(() ->
            ExtensionRegistry.load(
                config(List.of(), List.of("default")), setup(List.of(), Set.of("default", "G001"))))
        .hasFieldOrPropertyWithValue("code", "TOE-611")
        .hasMessage("built-in extension default cannot be disabled");
  }

  @Test
  void disablingAnUnknownExtensionIsAllowed() {
    assertThat(auditIds(ExtensionRegistry.load(config(List.of(), List.of("anthropic")), setup())))
        .isEmpty();
  }
}
