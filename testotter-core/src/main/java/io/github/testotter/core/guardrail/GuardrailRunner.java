package io.github.testotter.core.guardrail;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.TestotterExtension;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Runs the guardrail rules on a generated file and merges their violations into one feedback list
 * (LLD §10.4, §23.4). The language adapter's built-in rules run first, then the extension rules by
 * {@code order()} and ID. Every rule whose {@code appliesTo} contains the clause level runs once
 * per target clause; equal violations are reported once.
 */
public final class GuardrailRunner {

  /** An extension rule failed (LLD §17). */
  public static final String RULE_FAILED = "TOE-930";

  /** The setting of the built-in rules with {@code generate.maxTimeoutSeconds}. */
  public static final String MAX_TIMEOUT_SETTING = "maxTimeoutSeconds";

  /** Violations by line (none last), then rule ID, then message. */
  private static final Comparator<GuardrailViolation> ORDER =
      Comparator.<GuardrailViolation>comparingInt(v -> v.line().orElse(Integer.MAX_VALUE))
          .thenComparing(GuardrailViolation::ruleId)
          .thenComparing(GuardrailViolation::message);

  private final List<GuardrailRule> builtIns;
  private final List<GuardrailRule> extensions;

  private GuardrailRunner(
      final List<GuardrailRule> builtIns, final List<GuardrailRule> extensions) {
    this.builtIns = builtIns;
    this.extensions = extensions;
  }

  /**
   * Creates a runner and initialises the built-in rules with {@code maxTimeoutSeconds}. Extension
   * rules come from the extension registry, which has initialised them already (LLD §24.1).
   *
   * @param builtIns the language adapter's rules ({@code LanguageAdapter.guardrailRules()})
   * @param extensions the running extension rules
   * @param maxTimeoutSeconds {@code generate.maxTimeoutSeconds}, at least 1
   * @return the runner
   */
  public static GuardrailRunner create(
      final List<GuardrailRule> builtIns,
      final List<GuardrailRule> extensions,
      final int maxTimeoutSeconds) {
    if (maxTimeoutSeconds < 1) {
      throw new IllegalArgumentException("maxTimeoutSeconds must be at least 1");
    }
    final Map<String, String> settings =
        Map.of(MAX_TIMEOUT_SETTING, Integer.toString(maxTimeoutSeconds));
    builtIns.forEach(rule -> rule.init(new ExtensionContext(rule.id(), settings)));
    final List<GuardrailRule> sorted = new ArrayList<>(extensions);
    sorted.sort(
        Comparator.comparingInt(TestotterExtension::order).thenComparing(TestotterExtension::id));
    return new GuardrailRunner(List.copyOf(builtIns), List.copyOf(sorted));
  }

  /**
   * Checks a generated file for its target clauses.
   *
   * @param file the generated file
   * @param targets the target clauses with their steering
   * @return the violations, without duplicates, by line (none last), rule ID and message
   * @throws TestotterException {@code TOE-930} if an extension rule throws or returns {@code null}
   */
  public List<GuardrailViolation> check(
      final GeneratedFileView file, final List<GuardrailTarget> targets) {
    final Set<GuardrailViolation> violations = new LinkedHashSet<>();
    for (final GuardrailTarget target : targets) {
      for (final GuardrailRule rule : builtIns) {
        if (applies(rule, target)) {
          violations.addAll(rule.check(file, target.clause(), target.steering()));
        }
      }
      for (final GuardrailRule rule : extensions) {
        if (applies(rule, target)) {
          violations.addAll(extensionCheck(rule, file, target));
        }
      }
    }
    final List<GuardrailViolation> sorted = new ArrayList<>(violations);
    sorted.sort(ORDER);
    return List.copyOf(sorted);
  }

  /**
   * Renders violations as the numbered feedback list for the agent (LLD §10.4): one line per
   * violation, {@code <n>. <rule ID> (line <l>): <message>}, each followed by {@code \n}.
   *
   * @param violations the violations, in the order to show
   * @return the list; empty if there are none
   */
  public static String feedback(final List<GuardrailViolation> violations) {
    final StringBuilder text = new StringBuilder();
    for (int i = 0; i < violations.size(); i++) {
      final GuardrailViolation violation = violations.get(i);
      text.append(i + 1).append(". ").append(violation.ruleId());
      violation.line().ifPresent(line -> text.append(" (line ").append(line).append(')'));
      text.append(": ").append(violation.message()).append('\n');
    }
    return text.toString();
  }

  private static boolean applies(final GuardrailRule rule, final GuardrailTarget target) {
    return rule.appliesTo().contains(target.clause().level());
  }

  // An extension may fail in any way; the failure stops the unit with TOE-930 (LLD §23.4).
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private static List<GuardrailViolation> extensionCheck(
      final GuardrailRule rule, final GeneratedFileView file, final GuardrailTarget target) {
    final List<GuardrailViolation> result;
    try {
      result = rule.check(file, target.clause(), target.steering());
    } catch (RuntimeException e) {
      throw failed(rule, String.valueOf(e.getMessage()), e);
    }
    if (result == null || result.stream().anyMatch(Objects::isNull)) {
      throw failed(rule, "it returned null", null);
    }
    return result;
  }

  private static TestotterException failed(
      final GuardrailRule rule, final String problem, final Throwable cause) {
    return new TestotterException(
        RULE_FAILED,
        "guardrail rule " + rule.ruleId() + " of extension " + rule.id() + " failed: " + problem,
        "fix or disable the extension "
            + rule.id()
            + "; its TCK contract (GuardrailRuleContract)"
            + " shows the failing check",
        cause);
  }
}
