package io.github.testotter.generate.context;

import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** The outcome of building a context: the context, or the policy decision that stopped the unit. */
public sealed interface ContextResult permits ContextResult.Built, ContextResult.Blocked {

  /**
   * The context was built.
   *
   * @param context the context
   */
  record Built(GenerationContext context) implements ContextResult {
    /** Rejects a missing context. */
    public Built {
      Objects.requireNonNull(context, "context");
    }
  }

  /**
   * A policy denied a file or blocked the context; the unit stops with {@code BLOCKED_BY_POLICY}
   * (LLD §10.2).
   *
   * @param reason the decision's reason, prefixed with the policy ID
   */
  record Blocked(String reason) implements ContextResult {
    /** Rejects a missing reason. */
    public Blocked {
      Objects.requireNonNull(reason, "reason");
    }

    /**
     * The results of a blocked unit: every target is {@code BLOCKED_BY_POLICY} with the reason.
     *
     * @param unit the unit
     * @return one result per target, in target order
     */
    public List<ClauseResult> results(final GenerationUnit unit) {
      return unit.targets().stream()
          .map(target ->
              new ClauseResult(
                  unit.specPath(),
                  target.clause().id(),
                  ClauseStatus.BLOCKED_BY_POLICY,
                  Optional.of(reason)))
          .toList();
    }
  }
}
