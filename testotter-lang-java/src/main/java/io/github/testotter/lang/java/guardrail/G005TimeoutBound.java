package io.github.testotter.lang.java.guardrail;

import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.ArrayList;
import java.util.List;

/**
 * G005: every timeout bound is a literal of at most {@code generate.maxTimeoutSeconds} (setting
 * {@code maxTimeoutSeconds}, default 30).
 */
final class G005TimeoutBound extends JavaRule {

  /** The setting with the limit in seconds, passed by the rule runner. */
  static final String SETTING = "maxTimeoutSeconds";

  /** The default limit (LLD §26.1). */
  private static final long DEFAULT_SECONDS = 30;

  private long maxSeconds = DEFAULT_SECONDS;

  G005TimeoutBound() {
    super("G005");
  }

  /**
   * Reads the limit.
   *
   * @throws IllegalArgumentException if the setting is not a whole number of at least 1
   */
  @Override
  public void init(final ExtensionContext ctx) {
    final String value = ctx.settings().get(SETTING);
    if (value != null) {
      final long seconds = Long.parseLong(value);
      if (seconds < 1) {
        throw new IllegalArgumentException(SETTING + " must be at least 1: " + value);
      }
      maxSeconds = seconds;
    }
  }

  @Override
  List<GuardrailViolation> check(
      final JavaFile java,
      final GeneratedFileView file,
      final ClauseView clause,
      final EffectiveSteeringView steering) {
    final List<GuardrailViolation> violations = new ArrayList<>();
    for (final Timeouts.Bound bound : Timeouts.of(java)) {
      if (bound.duration().isEmpty()) {
        violations.add(
            at(
                bound.node(),
                "cannot verify the timeout of "
                    + bound.label()
                    + "; use a literal of at most "
                    + maxSeconds
                    + " s"));
      } else if (Timeouts.exceeds(bound.duration().get(), maxSeconds)) {
        violations.add(
            at(
                bound.node(),
                "the timeout "
                    + Timeouts.describe(bound.duration().get())
                    + " exceeds generate.maxTimeoutSeconds ("
                    + maxSeconds
                    + " s)"));
      }
    }
    return violations;
  }
}
