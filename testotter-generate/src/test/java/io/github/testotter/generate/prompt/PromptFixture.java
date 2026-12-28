package io.github.testotter.generate.prompt;

import io.github.testotter.core.steering.DirectorySteeringSource;
import io.github.testotter.core.steering.EffectiveSteering;
import io.github.testotter.core.steering.LoadedSteering;
import io.github.testotter.core.steering.SteeringResolver;
import io.github.testotter.generate.Budget;
import io.github.testotter.generate.Fixtures;
import io.github.testotter.generate.context.ContextBuilder;
import io.github.testotter.generate.context.ContextPolicyChain;
import io.github.testotter.generate.context.ContextResult;
import io.github.testotter.generate.context.DefaultContextPolicy;
import io.github.testotter.generate.context.GenerationContext;
import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.lang.java.JavaLanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.steering.SteeringLayer;
import io.github.testotter.spi.steering.SteeringSourceContext;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/** The generation context of the refund fixture, built with the real Java adapter and steering. */
final class PromptFixture {

  static final String TEST_CLASS = "com.acme.RefundSpecTest";

  private PromptFixture() {}

  static ContextPolicyChain chain() {
    return new ContextPolicyChain(
        new DefaultContextPolicy(List.of(), DefaultContextPolicy.DEFAULT_ALLOWLIST), List.of());
  }

  static GenerationContext context(final Path dir) {
    final ProjectLayout layout = Fixtures.refunds(dir);
    final GenerationUnit unit =
        Fixtures.refundUnit(dir, Optional.of(dir.resolve(Fixtures.MANAGED_CLASS)));
    final LoadedSteering loaded =
        LoadedSteering.load(
            List.of(
                new DirectorySteeringSource(
                    SteeringLayer.REPO, dir.resolve("testotter/steering"), 0)),
            new SteeringSourceContext(dir));
    final EffectiveSteering steering =
        SteeringResolver.resolve(loaded, unit.spec(), unit.targets().get(0).clause());
    final ContextResult result =
        new ContextBuilder(new JavaLanguageAdapter(), layout, chain())
            .build(unit, steering, new Budget(BigDecimal.ONE, 100_000, 10));
    return ((ContextResult.Built) result).context();
  }

  /** The problems the parser finds in {@code text}; fails if the answer is valid. */
  static List<String> problems(final GenerationContext context, final String text) {
    final ParsedResponse response =
        ResponseParser.parse(text, new ResponseExpectation(TEST_CLASS, context.targets()));
    if (response instanceof ParsedResponse.Invalid invalid) {
      return invalid.problems();
    }
    throw new AssertionError("expected problems, got " + response);
  }

  /** The answer the parser reads from {@code text}; fails if the answer has problems. */
  static AgentAnswer answer(final GenerationContext context, final String text) {
    final ParsedResponse response =
        ResponseParser.parse(text, new ResponseExpectation(TEST_CLASS, context.targets()));
    if (response instanceof ParsedResponse.Valid valid) {
      return valid.answer();
    }
    throw new AssertionError("expected an answer, got " + response);
  }

  static String golden(final String name) throws IOException {
    try (InputStream in = PromptFixture.class.getResourceAsStream("/golden/prompts/" + name)) {
      if (in == null) {
        throw new IOException("missing golden file " + name);
      }
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
