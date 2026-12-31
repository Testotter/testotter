package io.github.testotter.engine;

import io.github.testotter.core.lock.Baseline;
import io.github.testotter.core.lock.BaselineStore;
import io.github.testotter.core.project.ProjectSnapshot;
import io.github.testotter.core.report.ReportPublisher;
import io.github.testotter.core.verify.Verifier;
import io.github.testotter.engine.config.TestotterConfig;
import io.github.testotter.spi.lang.FilePlanSettings;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.report.ReportDocument;
import io.github.testotter.spi.report.ReportKind;
import io.github.testotter.spi.steering.SteeringSource;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * What every operation of an engine shares.
 *
 * @param config the configuration
 * @param env the environment
 * @param layout the project layout
 * @param adapter the language adapter
 * @param services the extensions and the policy chain
 */
record EngineContext(
    TestotterConfig config,
    EngineEnvironment env,
    ProjectLayout layout,
    LanguageAdapter adapter,
    EngineServices services) {

  /** Checks the configuration with every policy enforcer (LLD §26.2, §28.1). */
  void check(final String operation) {
    services.policies().checkConfig(operation, config.effective().view());
  }

  /** The project directory. */
  Path projectDir() {
    return env.projectDir();
  }

  /** The steering sources of the project. */
  List<SteeringSource> steeringSources() {
    return services.steeringSources(config, env.projectDir());
  }

  /** Loads the project as it is now. */
  ProjectSnapshot snapshot() {
    return ProjectSnapshot.load(
        new ProjectSnapshot.ProjectInputs(
            layout, config.specs(), steeringSources(), adapter, config.verify().pendingEnabled()));
  }

  /** The settings that {@code planFile} names test classes with (LLD §9.1). */
  FilePlanSettings filePlans() {
    return new FilePlanSettings(config.specs(), config.generate().integrationPackage());
  }

  /** The baseline store of {@code verify.orphans.baseline}. */
  BaselineStore baselineStore() {
    final String file = config.verify().orphans().baseline();
    return new BaselineStore(env.projectDir().resolve(file), file);
  }

  /** Runs the verifier on a snapshot (LLD §12). */
  io.github.testotter.core.verify.VerifyResult verify(final ProjectSnapshot snapshot) {
    final Optional<Baseline> baseline = baselineStore().read();
    return Verifier.verify(
        snapshot.verifyInput(
            env.projectDir(),
            baseline,
            config.verify().orphans().exclude(),
            config.verify().pendingEnabled()));
  }

  /** Publishes a report through the report sinks (LLD §23.6). */
  void publish(final ReportKind kind, final String json) {
    new ReportPublisher(services.reportSinks(), config.extensions().required(), env.warnings())
        .publish(kind, new ReportDocument(json));
  }

  /** A path as text with {@code /}. */
  static String slashes(final Path path) {
    return path.toString().replace('\\', '/');
  }
}
