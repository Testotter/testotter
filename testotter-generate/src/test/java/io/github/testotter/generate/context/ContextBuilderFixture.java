package io.github.testotter.generate.context;

import static io.github.testotter.generate.Fixtures.MANAGED_CLASS;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.steering.EffectiveSteering;
import io.github.testotter.generate.Budget;
import io.github.testotter.generate.Fixtures;
import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.lang.java.JavaLanguageAdapter;
import io.github.testotter.spi.context.ContextPolicy;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.SubjectModel;
import io.github.testotter.spi.lang.SupportIndex;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

/** Builds contexts of the refund fixture with the Java adapter. */
class ContextBuilderFixture {

  static final Budget BUDGET = new Budget(BigDecimal.ONE, 1000, 10);
  static final Path SUBJECT = Path.of("src/main/java/com/acme/RefundService.java");
  static final Path SUPPORT = Path.of("src/testotterSupport/java/com/acme/support/Orders.java");
  static final EffectiveSteering STEERING =
      new EffectiveSteering(List.of(), "Use AssertJ.\n", "sha256:steering");

  @TempDir Path dir;

  ProjectLayout layout;

  @BeforeEach
  void copyFixture() {
    layout = Fixtures.refunds(dir);
  }

  ContextResult build(
      final GenerationUnit unit, final List<String> allowlist, final List<ContextPolicy> others) {
    final ContextPolicyChain chain =
        new ContextPolicyChain(new DefaultContextPolicy(List.of(), allowlist), others);
    return new ContextBuilder(new JavaLanguageAdapter(), layout, chain)
        .build(unit, STEERING, BUDGET);
  }

  ContextResult build(final GenerationUnit unit) {
    return build(unit, DefaultContextPolicy.DEFAULT_ALLOWLIST, List.of());
  }

  GenerationUnit unit() {
    return Fixtures.refundUnit(dir, Optional.of(dir.resolve(MANAGED_CLASS)));
  }

  static GenerationContext built(final ContextResult result) {
    assertThat(result).isInstanceOf(ContextResult.Built.class);
    return ((ContextResult.Built) result).context();
  }

  /** An adapter whose subject is a support file, as for a driver at the integration level. */
  static LanguageAdapter supportOnlyAdapter() {
    return (LanguageAdapter)
        Proxy.newProxyInstance(
            Thread.currentThread().getContextClassLoader(),
            new Class<?>[] {LanguageAdapter.class},
            (proxy, method, args) ->
                switch (method.getName()) {
                  case "describeSubject" ->
                      new SubjectModel("driver", "sha256:1", List.of(SUPPORT), List.of());
                  case "indexSupport" ->
                      new SupportIndex("index", "sha256:2", List.of(SUPPORT), List.of());
                  default -> throw new UnsupportedOperationException(method.getName());
                });
  }
}
