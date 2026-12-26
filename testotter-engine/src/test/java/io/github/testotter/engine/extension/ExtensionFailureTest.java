package io.github.testotter.engine.extension;

import static io.github.testotter.engine.extension.RegistryFixture.builtIn;
import static io.github.testotter.engine.extension.RegistryFixture.config;
import static io.github.testotter.engine.extension.RegistryFixture.external;
import static io.github.testotter.engine.extension.RegistryFixture.setup;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.engine.extension.fixtures.BadRangeAudit;
import io.github.testotter.engine.extension.fixtures.FailingAudit;
import io.github.testotter.engine.extension.fixtures.NoDefaultConstructorAudit;
import io.github.testotter.engine.extension.fixtures.OldAudit;
import io.github.testotter.model.TestotterException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExtensionFailureTest {

  @TempDir Path dir;

  @Test
  void incompatibleExtensionIsNamedWithBothVersions() {
    assertThatThrownBy(() ->
            ExtensionRegistry.load(
                config(List.of("old"), List.of()), setup(external(dir, OldAudit.class))))
        .isInstanceOf(TestotterException.class)
        .hasFieldOrPropertyWithValue("code", "TOE-613")
        .hasMessage(
            "extension old supports testotter-spi [0.1,0.2), but this is testotter-spi 1.0");
  }

  @Test
  void invalidRangeIsAnError() {
    assertThatThrownBy(() ->
            ExtensionRegistry.load(
                config(List.of(), List.of()), setup(builtIn(dir, BadRangeAudit.class))))
        .hasFieldOrPropertyWithValue("code", "TOE-613")
        .hasMessage(
            "extension bad-range declares an invalid spiRange: invalid SPI version range '1.0': expected e.g. [1.0,2.0)")
        .hasCauseInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void failingInitIsNamed() {
    assertThatThrownBy(() ->
            ExtensionRegistry.load(
                config(List.of(), List.of()), setup(builtIn(dir, FailingAudit.class))))
        .hasFieldOrPropertyWithValue("code", "TOE-614")
        .hasMessage("extension failing failed to initialise: missing setting endpoint")
        .hasCauseInstanceOf(IllegalStateException.class);
  }

  @Test
  void providerThatCannotBeCreatedIsAnError() {
    assertThatThrownBy(() ->
            ExtensionRegistry.load(
                config(List.of(), List.of()),
                setup(external(dir, NoDefaultConstructorAudit.class))))
        .hasFieldOrPropertyWithValue("code", "TOE-614")
        .hasMessageStartingWith("cannot load AuditSink extensions: ");
  }
}
