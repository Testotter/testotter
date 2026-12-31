package com.acme.testotter.guardrail;

import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.tck.GuardrailRuleContract;
import io.github.testotter.tck.GuardrailSample;
import java.util.ArrayList;
import java.util.List;

/** The Acme guardrail passes its contract, also on a sample that breaks it. */
class AcmeInternalHostRuleContractTest extends GuardrailRuleContract {

  @Override
  protected GuardrailRule extension() {
    return new AcmeInternalHostRule();
  }

  @Override
  protected List<GuardrailSample> samples() {
    final List<GuardrailSample> samples = new ArrayList<>(GuardrailSample.defaults());
    samples.add(AcmeInternalHostRuleTest.sample(AcmeInternalHostRuleTest.VIOLATING));
    return samples;
  }
}
