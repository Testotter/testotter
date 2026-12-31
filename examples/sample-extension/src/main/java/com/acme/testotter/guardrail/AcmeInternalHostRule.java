package com.acme.testotter.guardrail;

import com.acme.testotter.Acme;
import io.github.testotter.model.Level;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Guardrail {@value #RULE_ID} (extension ID {@code acme-guardrails}): a generated test names no
 * Acme internal host ({@code *.acme.internal}); tests reach Acme environments through drivers and
 * probes. One violation per line that names such a host, on both levels. The check reads only the
 * source text.
 */
public final class AcmeInternalHostRule implements GuardrailRule {

  /** The extension ID. */
  public static final String EXTENSION_ID = "acme-guardrails";

  /** The rule ID. */
  public static final String RULE_ID = "X-ACME-001";

  private static final Pattern HOST =
      Pattern.compile("\\b[A-Za-z0-9.-]+\\.acme\\.internal\\b", Pattern.CASE_INSENSITIVE);
  private static final Pattern LINE_BREAK = Pattern.compile("\\r\\n|\\r|\\n");

  /** Creates the rule; {@code ServiceLoader} calls this constructor. */
  public AcmeInternalHostRule() {
    // Stateless.
  }

  @Override
  public String id() {
    return EXTENSION_ID;
  }

  @Override
  public String spiRange() {
    return Acme.SPI_RANGE;
  }

  @Override
  public String ruleId() {
    return RULE_ID;
  }

  @Override
  public Set<Level> appliesTo() {
    return Set.of(Level.UNIT, Level.INTEGRATION);
  }

  @Override
  public List<GuardrailViolation> check(
      final GeneratedFileView file, final ClauseView clause, final EffectiveSteeringView steering) {
    final List<GuardrailViolation> violations = new ArrayList<>();
    final String[] lines = LINE_BREAK.split(file.source(), -1);
    for (int i = 0; i < lines.length; i++) {
      final Matcher host = HOST.matcher(lines[i]);
      if (host.find()) {
        violations.add(
            new GuardrailViolation(
                RULE_ID,
                "the test names the Acme internal host "
                    + host.group()
                    + "; reach Acme environments through a driver or probe",
                Optional.of(i + 1)));
      }
    }
    return violations;
  }
}
