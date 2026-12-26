package io.github.testotter.engine.extension;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import io.github.testotter.spi.TestotterExtension;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExtensionSpisTest {

  @Test
  void registryDiscoversEveryExtensionSpi() {
    final List<String> spis =
        new ClassFileImporter()
            .importPackages("io.github.testotter.spi").stream()
                .filter(JavaClass::isInterface)
                .filter(type -> type.isAssignableTo(TestotterExtension.class))
                .filter(type -> !type.isEquivalentTo(TestotterExtension.class))
                .map(JavaClass::getName)
                .toList();

    assertThat(ExtensionRegistry.SPIS.stream().map(Class::getName))
        .containsExactlyInAnyOrderElementsOf(spis);
  }
}
