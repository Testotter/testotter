package com.acme.testotter.policy;

import com.acme.testotter.Acme;
import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.policy.AgentCallView;
import io.github.testotter.spi.policy.EffectiveConfigView;
import io.github.testotter.spi.policy.PolicyDecision;
import io.github.testotter.spi.policy.PolicyEnforcer;

/**
 * Allows agent calls to one model only (ID {@code acme-model-policy}). The setting {@code model}
 * names it; without the setting it is {@value #DEFAULT_MODEL}. Every other model, an unset one
 * included, is denied right before the call, so {@code testotter generate} ends with {@code
 * TOE-401} (CLI exit code 3). The configuration itself is always allowed, so lint, verify and
 * coverage never depend on the generate settings.
 */
public final class AcmeModelPolicy implements PolicyEnforcer {

  /** The extension ID. */
  public static final String EXTENSION_ID = "acme-model-policy";

  /** The model allowed when the setting {@code model} is not set. */
  public static final String DEFAULT_MODEL = "acme-approved-model";

  private String allowedModel = DEFAULT_MODEL;

  /** Creates the policy; {@code ServiceLoader} calls this constructor. */
  public AcmeModelPolicy() {
    // Configured by init.
  }

  @Override
  public String id() {
    return EXTENSION_ID;
  }

  @Override
  public String spiRange() {
    return Acme.SPI_RANGE;
  }

  /**
   * {@inheritDoc}
   *
   * @throws IllegalArgumentException if the setting {@code model} is blank
   */
  @Override
  public void init(final ExtensionContext context) {
    final String model = context.settings().get("model");
    if (model != null) {
      if (model.isBlank()) {
        throw new IllegalArgumentException("the setting 'model' must not be blank");
      }
      allowedModel = model.strip();
    }
  }

  @Override
  public PolicyDecision checkConfig(final EffectiveConfigView config) {
    return PolicyDecision.allow();
  }

  @Override
  public PolicyDecision checkAgentCall(final AgentCallView call) {
    if (allowedModel.equals(call.modelId())) {
      return PolicyDecision.allow();
    }
    final String model = call.modelId().isEmpty() ? "no model" : "model " + call.modelId();
    return PolicyDecision.deny(
        "Acme allows only the model " + allowedModel + ", the call names " + model);
  }
}
