package io.github.testotter.generate.context;

import io.github.testotter.core.spec.Glob;
import io.github.testotter.generate.GenerateErrors;
import io.github.testotter.spi.context.ContentOrigin;
import io.github.testotter.spi.context.ContextDecision;
import io.github.testotter.spi.context.ContextPolicy;
import io.github.testotter.spi.context.ContextPurpose;
import io.github.testotter.spi.context.FileDecision;
import io.github.testotter.spi.context.GenerationContextView;
import io.github.testotter.spi.policy.EffectiveConfigView;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * The built-in {@code default} context policy, always first in the chain and never disabled (LLD
 * §10.2): it redacts AWS access keys, generic secrets, private key blocks and the {@code
 * generate.redact} patterns, and admits only files matching {@code generate.contextAllowlist}; the
 * managed test class is always admitted.
 */
public final class DefaultContextPolicy implements ContextPolicy {

  /** The policy ID. */
  public static final String EXTENSION_ID = "default";

  /** The text that replaces a secret. */
  public static final String REDACTED = "[REDACTED]";

  /** The default of {@code generate.contextAllowlist} (LLD §26.1). */
  public static final List<String> DEFAULT_ALLOWLIST =
      List.of("src/main/java/**", "src/testotterSupport/java/**");

  private static final Pattern PRIVATE_KEY =
      Pattern.compile(
          "-----BEGIN ([A-Z0-9 ]*)PRIVATE KEY-----.*?-----END \\1PRIVATE KEY-----", Pattern.DOTALL);
  private static final Pattern AWS_KEY = Pattern.compile("AKIA[0-9A-Z]{16}");
  private static final Pattern SECRET =
      Pattern.compile("(?i)((?:secret|password|token)\\s*[:=]\\s*)\\S+");

  private final List<Pattern> redact;
  private final List<Glob> allowlist;

  /**
   * Creates the policy.
   *
   * @param redact the {@code generate.redact} patterns (Java regular expressions)
   * @param allowlist the {@code generate.contextAllowlist} globs, relative to the project
   * @throws io.github.testotter.model.TestotterException {@code TOE-901} if a pattern or glob is
   *     invalid
   */
  public DefaultContextPolicy(final List<String> redact, final List<String> allowlist) {
    final List<Pattern> patterns = new ArrayList<>();
    for (final String pattern : redact) {
      try {
        patterns.add(Pattern.compile(pattern));
      } catch (PatternSyntaxException e) {
        throw GenerateErrors.invalidRequest(
            "invalid generate.redact pattern '" + pattern + "': " + e.getDescription(), e);
      }
    }
    final List<Glob> globs = new ArrayList<>();
    for (final String glob : allowlist) {
      try {
        globs.add(Glob.compile(glob));
      } catch (IllegalArgumentException e) {
        throw GenerateErrors.invalidRequest(
            "invalid generate.contextAllowlist entry: " + e.getMessage(), e);
      }
    }
    this.redact = List.copyOf(patterns);
    this.allowlist = List.copyOf(globs);
  }

  /**
   * Creates the policy from {@code generate.redact} and {@code generate.contextAllowlist} of the
   * effective configuration; a missing allowlist takes its default.
   *
   * @param config the effective configuration
   * @return the policy
   */
  public static DefaultContextPolicy of(final EffectiveConfigView config) {
    return new DefaultContextPolicy(
        config.list("generate.redact"),
        config.get("generate.contextAllowlist").isPresent()
            ? config.list("generate.contextAllowlist")
            : DEFAULT_ALLOWLIST);
  }

  @Override
  public String id() {
    return EXTENSION_ID;
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  @Override
  public FileDecision admitFile(final Path repoRelativePath, final ContextPurpose purpose) {
    if (purpose == ContextPurpose.MANAGED_TEST) {
      return FileDecision.allow();
    }
    final String path = repoRelativePath.toString().replace('\\', '/');
    return allowlist.stream().anyMatch(glob -> glob.matches(path))
        ? FileDecision.allow()
        : FileDecision.deny(path + " is not in generate.contextAllowlist");
  }

  @Override
  public String transform(final String content, final ContentOrigin origin) {
    String text = PRIVATE_KEY.matcher(content).replaceAll(REDACTED);
    text = AWS_KEY.matcher(text).replaceAll(REDACTED);
    text = SECRET.matcher(text).replaceAll(m -> Matcher.quoteReplacement(m.group(1) + REDACTED));
    for (final Pattern pattern : redact) {
      text = pattern.matcher(text).replaceAll(REDACTED);
    }
    return text;
  }

  @Override
  public ContextDecision review(final GenerationContextView context) {
    return ContextDecision.allow();
  }
}
