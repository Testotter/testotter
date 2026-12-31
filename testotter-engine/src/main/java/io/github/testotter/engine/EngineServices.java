package io.github.testotter.engine;

import io.github.testotter.core.report.CoberturaReportSink;
import io.github.testotter.core.report.HtmlReportSink;
import io.github.testotter.core.report.JsonReportSink;
import io.github.testotter.core.steering.DirectorySteeringSource;
import io.github.testotter.core.steering.JarSteeringSource;
import io.github.testotter.engine.audit.AuditContext;
import io.github.testotter.engine.audit.AuditLog;
import io.github.testotter.engine.audit.FileAuditSink;
import io.github.testotter.engine.config.TestotterConfig;
import io.github.testotter.engine.extension.ExtensionRegistry;
import io.github.testotter.engine.extension.ExtensionSetup;
import io.github.testotter.engine.policy.AgentGate;
import io.github.testotter.engine.policy.PolicyChain;
import io.github.testotter.spi.TestotterExtension;
import io.github.testotter.spi.audit.AuditSink;
import io.github.testotter.spi.generate.AgentCallGate;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.policy.PolicyEnforcer;
import io.github.testotter.spi.report.ReportSink;
import io.github.testotter.spi.steering.SteeringLayer;
import io.github.testotter.spi.steering.SteeringSource;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** The extensions of an engine and the plumbing built on them (LLD §24, §25.2, §28). */
final class EngineServices {

  /** Built-in extensions that cannot be disabled (LLD §24.1). */
  private static final Set<String> MANDATORY = Set.of("default");

  private final ExtensionRegistry registry;
  private final PolicyChain policies;
  private final AgentGate gate;

  private EngineServices(
      final ExtensionRegistry registry, final PolicyChain policies, final AgentGate gate) {
    this.registry = registry;
    this.policies = policies;
    this.gate = gate;
  }

  /** Discovers the extensions and builds the policy chain. */
  static EngineServices create(final TestotterConfig config, final EngineEnvironment env) {
    final ExtensionRegistry registry =
        ExtensionRegistry.load(
            config.extensions(),
            new ExtensionSetup(
                TestotterVersion.spi(),
                builtIns(config, env),
                MANDATORY,
                env.extensionSources(),
                Optional.of(env.projectDir())));
    final AuditLog audit =
        new AuditLog(
            registry.extensions(AuditSink.class), config.extensions().required(), env.warnings());
    final AuditContext context =
        new AuditContext(
            env.clock(),
            TestotterVersion.current(),
            env.user(),
            String.valueOf(env.projectDir().toAbsolutePath().normalize().getFileName()));
    final PolicyChain policies =
        new PolicyChain(registry.extensions(PolicyEnforcer.class), audit, context);
    return new EngineServices(registry, policies, new AgentGate(policies, audit, context));
  }

  /** The report sinks and the audit sink the engine constructs (LLD §23.6, §28.2). */
  private static List<TestotterExtension> builtIns(
      final TestotterConfig config, final EngineEnvironment env) {
    final List<TestotterExtension> builtIns = new ArrayList<>();
    builtIns.add(new JsonReportSink(env.outputDir()));
    if (config.coverage().cobertura()) {
      builtIns.add(new CoberturaReportSink(env.projectDir(), env.outputDir(), env.clock()));
    }
    if (config.coverage().html()) {
      builtIns.add(new HtmlReportSink(env.projectDir(), env.outputDir()));
    }
    builtIns.add(new FileAuditSink(env.outputDir()));
    return builtIns;
  }

  /** The layout from the configuration, relative to the project (LLD §26.1). */
  static ProjectLayout layout(final TestotterConfig config, final EngineEnvironment env) {
    final Path dir = env.projectDir();
    final TestotterConfig.Layout layout = config.layout();
    return new ProjectLayout(
        dir,
        layout.mainSources().stream().map(dir::resolve).toList(),
        layout.supportSources().stream().map(dir::resolve).toList(),
        List.of(dir.resolve(layout.unitTests()), dir.resolve(layout.integrationTests())),
        layout.handWrittenTests().stream().map(dir::resolve).toList(),
        env.compileClasspath(),
        env.testRuntimeClasspath());
  }

  /** The running language adapter with the configured ID. */
  LanguageAdapter language(final String id) {
    return registry.extensions(LanguageAdapter.class).stream()
        .filter(adapter -> adapter.id().equals(id))
        .findFirst()
        .orElseThrow(() -> EngineErrors.noLanguage(id));
  }

  /**
   * The steering sources: packs and directories from the configuration, then the steering source
   * extensions (LLD §7.2, §23.5).
   */
  List<SteeringSource> steeringSources(final TestotterConfig config, final Path projectDir) {
    final List<SteeringSource> sources = new ArrayList<>();
    if (!config.steering().packs().isEmpty()) {
      sources.add(
          new JarSteeringSource(
              config.steering().packs().stream().map(projectDir::resolve).toList(), 0));
    }
    final List<String> dirs = config.steering().dirs();
    for (int i = 0; i < dirs.size(); i++) {
      sources.add(
          new DirectorySteeringSource(SteeringLayer.REPO, projectDir.resolve(dirs.get(i)), i));
    }
    sources.addAll(registry.extensions(SteeringSource.class));
    return sources;
  }

  /**
   * The running extensions of an SPI.
   *
   * @param <T> the SPI type
   * @param spi the extension SPI
   * @return the extensions, by {@code order()}, then ID
   */
  <T extends TestotterExtension> List<T> extensions(final Class<T> spi) {
    return registry.extensions(spi);
  }

  /** The policy and audit gate of agent calls (LLD §28.3). */
  AgentCallGate gate() {
    return gate;
  }

  /** The running report sinks. */
  List<ReportSink> reportSinks() {
    return registry.extensions(ReportSink.class);
  }

  /** The policy chain over the running enforcers. */
  PolicyChain policies() {
    return policies;
  }
}
