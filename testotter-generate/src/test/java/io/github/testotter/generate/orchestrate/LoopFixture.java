package io.github.testotter.generate.orchestrate;

import io.github.testotter.core.project.ProjectSnapshot;
import io.github.testotter.core.steering.DirectorySteeringSource;
import io.github.testotter.generate.Fixtures;
import io.github.testotter.generate.plan.Plan;
import io.github.testotter.lang.java.JavaLanguageAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.context.ContextPolicy;
import io.github.testotter.spi.generate.GenerateRequest;
import io.github.testotter.spi.generate.GenerationEnvironment;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.policy.EffectiveConfigView;
import io.github.testotter.spi.steering.SteeringLayer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The refunds project without its managed class and lock, with compiled main classes, scripted
 * answers and a recording gate: every clause is {@code MISSING_TEST}.
 */
final class LoopFixture {

  final Path dir;
  final ProjectLayout layout;
  final Map<String, String> config = new TreeMap<>();
  final RecordingAgents agents = new RecordingAgents();
  final List<AgentAdapterFactory> factories = new ArrayList<>(List.of(agents));
  final List<ContextPolicy> policies = new ArrayList<>();
  RecordingGate gate = new RecordingGate();
  LanguageAdapter language = new JavaLanguageAdapter();

  LoopFixture(final Path dir) {
    this.dir = dir;
    Fixtures.refunds(dir);
    ProjectFiles.delete(dir.resolve(Fixtures.MANAGED_CLASS));
    ProjectFiles.delete(dir.resolve("testotter/locks/specs/refund.md.lock.json"));
    final Path classes = dir.resolve("build/main-classes");
    ProjectFiles.compileMain(classes);
    final List<Path> classpath = new ArrayList<>(List.of(classes));
    classpath.addAll(ProjectFiles.generatedTestClasspath());
    final ProjectLayout base = Fixtures.layout(dir);
    this.layout =
        new ProjectLayout(
            dir,
            base.mainSources(),
            base.supportSources(),
            base.managedTestSources(),
            base.handWrittenTestSources(),
            classpath,
            classpath,
            dir.resolve("build/testotter/generate/classes"));
    config.put("agent.generate.adapter", "scripted");
    config.put("agent.generate.settings.dir", "scripted");
  }

  /** Replaces text in a project file. */
  void edit(final String file, final String target, final String replacement) {
    final String text = read(file);
    if (!text.contains(target)) {
      throw new IllegalArgumentException(target + " is not in " + file);
    }
    write(file, text.replace(target, replacement));
  }

  /** Scripts the answer of an attempt: {@code response} is JSON, sent as compact JSON. */
  LoopFixture script(final String clauseIds, final int attempt, final String response) {
    return script(clauseIds, attempt, response, "0.01");
  }

  LoopFixture script(
      final String clauseIds, final int attempt, final String response, final String cost) {
    write(
        "scripted/" + clauseIds + "." + attempt + ".json",
        "{\"response\": "
            + response
            + ", \"usage\": {\"inputTokens\": 100, \"outputTokens\": 50, \"costUsd\": "
            + cost
            + "}, \"modelId\": \"scripted-model\"}");
    return this;
  }

  void write(final String file, final String text) {
    try {
      final Path target = dir.resolve(file);
      Files.createDirectories(target.getParent());
      Files.writeString(target, text, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  String read(final String file) {
    try {
      return Files.readString(dir.resolve(file), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  GenerationEnvironment env() {
    return new GenerationEnvironment(
        layout,
        new EffectiveConfigView(config),
        language,
        factories,
        new NoCredentials(),
        policies,
        List.of(),
        List.of(
            new DirectorySteeringSource(SteeringLayer.REPO, dir.resolve("testotter/steering"), 0)),
        gate,
        Clock.fixed(Instant.parse("2026-12-28T10:00:00Z"), ZoneOffset.UTC),
        dir.resolve("build/testotter"),
        "0.2.0-test",
        warning -> {});
  }

  OrchestrationResult run() {
    return run(Answers.request(false, false));
  }

  OrchestrationResult run(final GenerateRequest request) {
    final AtomicLong ticks = new AtomicLong();
    final Orchestrator orchestrator =
        new Orchestrator(env(), () -> ticks.addAndGet(1_000_000), StrengthCheck.NONE);
    final GenerationSettings settings = GenerationSettings.of(new EffectiveConfigView(config));
    final ProjectSnapshot snapshot = orchestrator.snapshot(settings);
    final Plan plan = orchestrator.plan(request, settings, snapshot);
    return orchestrator.run(request, settings, snapshot, plan, outcome -> {});
  }
}
