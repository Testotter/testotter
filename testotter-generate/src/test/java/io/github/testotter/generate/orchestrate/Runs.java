package io.github.testotter.generate.orchestrate;

import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.lock.LockStore;
import io.github.testotter.generate.Fixtures;
import io.github.testotter.generate.Generator;
import io.github.testotter.generate.plan.Plan;
import io.github.testotter.spi.generate.GenerateRequest;
import io.github.testotter.spi.generate.GenerateResult;
import io.github.testotter.spi.generate.GenerationEnvironment;
import io.github.testotter.spi.policy.EffectiveConfigView;
import java.nio.file.Files;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/** Whole generation runs on a {@link LoopFixture}, and what they leave in the project. */
final class Runs {

  private Runs() {}

  /** Runs a whole generation, writing what it accepts. */
  static GenerateResult generate(final LoopFixture fixture, final GenerateRequest request) {
    final AtomicLong ticks = new AtomicLong();
    final GenerationEnvironment env = fixture.env();
    return new Generator(
            env, new Orchestrator(env, () -> ticks.addAndGet(1_000_000), StrengthCheck.NONE))
        .generate(request);
  }

  static GenerateResult generate(final LoopFixture fixture) {
    return generate(fixture, Answers.request(false, false));
  }

  /** The plan of a normal run on the project as it is now. */
  static Plan plan(final LoopFixture fixture) {
    final Orchestrator orchestrator = new Orchestrator(fixture.env());
    final GenerationSettings settings =
        GenerationSettings.of(new EffectiveConfigView(fixture.config));
    return orchestrator.plan(
        Answers.request(false, false), settings, orchestrator.snapshot(settings));
  }

  /** The lock file of the refund spec. */
  static Optional<LockFile> lock(final LoopFixture fixture) {
    return new LockStore(fixture.dir).read(Answers.SPEC);
  }

  /** The managed class, if it exists. */
  static Optional<String> managed(final LoopFixture fixture) {
    return Files.exists(fixture.dir.resolve(Fixtures.MANAGED_CLASS))
        ? Optional.of(fixture.read(Fixtures.MANAGED_CLASS.toString()))
        : Optional.empty();
  }
}
