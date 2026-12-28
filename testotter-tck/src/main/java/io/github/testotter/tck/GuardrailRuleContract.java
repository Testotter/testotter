package io.github.testotter.tck;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Contract for a {@link GuardrailRule} (LLD §29): checks are deterministic, violations are well
 * formed, and checking touches neither the file system nor the network. The inputs come from {@link
 * #samples()}; override it to reach the rule's violations.
 *
 * <p>File and network access is found two ways: statically, by the classes that the rule class and
 * the classes of its package refer to (file, channel, network and process APIs; {@code Path} is
 * allowed as a value), and at run time, by the JDK Flight Recorder file and socket events of the
 * checks on the test thread.
 */
// The checks are public: they are API that extension projects inherit from another package.
@SuppressWarnings("PMD.JUnitJupiterTestShouldBePackagePrivate")
public abstract class GuardrailRuleContract extends ExtensionContract<GuardrailRule> {

  /**
   * Built-in rule IDs ({@code G001}) and extension rule IDs ({@code X-<org>-NNN}), LLD §23.4. The
   * org part has no empty segment: the check also rejects {@code --} (a class instead of a repeated
   * group keeps the pattern linear, Sonar S5998).
   */
  private static final Pattern RULE_ID = Pattern.compile("^(G\\d{3}|X-[A-Z0-9][A-Z0-9-]*-\\d{3})$");

  /** Classes that access files, the network or processes. */
  private static final List<String> FORBIDDEN =
      List.of(
          "java/io/File",
          "java/io/RandomAccessFile",
          "java/nio/channels/",
          "java/nio/file/",
          "java/net/",
          "java/util/zip/ZipFile",
          "java/util/jar/JarFile",
          "java/lang/ProcessBuilder");

  /** Value types inside the forbidden packages. */
  private static final List<String> ALLOWED =
      List.of("java/nio/file/Path", "java/net/URI", "java/net/URLEncoder", "java/net/URLDecoder");

  /** Creates the contract. */
  protected GuardrailRuleContract() {
    super();
  }

  /**
   * Returns the guardrail rule under test.
   *
   * @return the guardrail rule under test
   */
  @Override
  protected abstract GuardrailRule extension();

  /**
   * Returns the inputs to check.
   *
   * @return by default {@link GuardrailSample#defaults()}
   */
  protected List<GuardrailSample> samples() {
    return GuardrailSample.defaults();
  }

  /** The rule ID is {@code G} and three digits, or {@code X-<org>-NNN}. */
  @Test
  public void ruleIdHasTheReservedFormat() {
    assertThat(extension().ruleId()).as("rule id").matches(RULE_ID).doesNotContain("--");
  }

  /** The rule applies to at least one level. */
  @Test
  public void appliesToALevel() {
    assertThat(extension().appliesTo()).as("appliesTo").isNotEmpty().doesNotContainNull();
  }

  /** Repeated checks, on the same and on a new instance, give equal results. */
  @Test
  public void checksAreDeterministic() {
    final GuardrailRule first = initialised();
    final List<List<GuardrailViolation>> expected = checks(first);
    assertThat(checks(first)).as("repeated checks").isEqualTo(expected);
    assertThat(checks(initialised())).as("checks of a new instance").isEqualTo(expected);
  }

  /** Violations carry the rule ID, a message and a line of at least 1. */
  @Test
  public void violationsAreWellFormed() {
    final GuardrailRule rule = initialised();
    final List<List<GuardrailViolation>> results = checks(rule);
    assertThat(results).as("results").doesNotContainNull();
    for (final List<GuardrailViolation> violations : results) {
      assertThat(violations).as("violations").doesNotContainNull();
      assertThat(violations)
          .allSatisfy(violation -> {
            assertThat(violation.ruleId()).as("violation rule id").isEqualTo(rule.ruleId());
            assertThat(violation.message()).as("violation message").isNotBlank();
            violation.line().ifPresent(line -> assertThat(line).as("line").isPositive());
          });
    }
  }

  /** The rule's classes refer to no file, network or process API, and checks do no I/O. */
  @Test
  public void checksTouchNoFilesOrNetwork() {
    final GuardrailRule rule = initialised();
    assertThat(
            ClassReferences.closure(rule.getClass()).stream()
                .filter(GuardrailRuleContract::forbidden)
                .toList())
        .as("file, network and process APIs used by %s", rule.getClass().getName())
        .isEmpty();
    // A first run loads the classes the checks need, so class loading is not recorded.
    checks(rule);
    assertThat(IoProbe.record(() -> checks(rule)))
        .as("file and socket I/O while checking")
        .isEmpty();
  }

  private static boolean forbidden(final String reference) {
    return FORBIDDEN.stream().anyMatch(reference::startsWith) && !ALLOWED.contains(reference);
  }

  private List<List<GuardrailViolation>> checks(final GuardrailRule rule) {
    final List<List<GuardrailViolation>> results = new ArrayList<>();
    for (final GuardrailSample sample : samples()) {
      results.add(rule.check(sample.file(), sample.clause(), sample.steering()));
    }
    return results;
  }

  private GuardrailRule initialised() {
    final GuardrailRule rule = extension();
    rule.init(new ExtensionContext(rule.id(), Map.of()));
    return rule;
  }
}
