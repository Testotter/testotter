package io.github.testotter.spi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.testotter.model.Level;
import io.github.testotter.spi.lang.ProjectLayout;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The project directory of {@link ExtensionContext} and the class paths per level (plan T10.5). */
class ProjectContextTest {

  @Test
  void extensionContextCarriesAnOptionalProjectDirectory() {
    final ExtensionContext withProject =
        new ExtensionContext("acme-audit", Map.of(), Optional.of(Path.of("project")));

    assertThat(new ExtensionContext("acme-audit", Map.of()).projectDir()).isEmpty();
    assertThat(withProject.projectDir()).contains(Path.of("project"));
    assertThatNullPointerException()
        .isThrownBy(() -> new ExtensionContext("acme-audit", Map.of(), null))
        .withMessage("projectDir");
  }

  @Test
  void projectLayoutHasClassPathsPerLevel() {
    final Path project = Path.of("project");
    final List<Path> unitCompile = List.of(Path.of("unit-compile"));
    final List<Path> unitRuntime = List.of(Path.of("unit-runtime"));
    final List<Path> integrationCompile = List.of(Path.of("integration-compile"));
    final List<Path> integrationRuntime = List.of(Path.of("integration-runtime"));
    final ProjectLayout layout =
        new ProjectLayout(
            project,
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            unitCompile,
            unitRuntime,
            integrationCompile,
            integrationRuntime,
            Path.of("out"));
    final ProjectLayout shared =
        new ProjectLayout(
            project, List.of(), List.of(), List.of(), List.of(), unitCompile, unitRuntime);

    final ProjectLayout integration = layout.forLevel(Level.INTEGRATION);

    assertThat(layout.forLevel(Level.UNIT)).isSameAs(layout);
    assertThat(integration.compileClasspath()).isEqualTo(integrationCompile);
    assertThat(integration.testRuntimeClasspath()).isEqualTo(integrationRuntime);
    assertThat(integration.outputDir()).isEqualTo(Path.of("out"));
    assertThat(shared.integrationCompileClasspath()).isEqualTo(unitCompile);
    assertThat(shared.integrationRuntimeClasspath()).isEqualTo(unitRuntime);
    assertThat(shared.forLevel(Level.INTEGRATION).compileClasspath()).isEqualTo(unitCompile);
  }
}
