package io.github.testotter.generate.context;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.context.ContentKind;
import io.github.testotter.spi.context.ContentOrigin;
import io.github.testotter.spi.context.ContextDecision;
import io.github.testotter.spi.context.ContextPolicy;
import io.github.testotter.spi.context.ContextPurpose;
import io.github.testotter.spi.context.FileDecision;
import io.github.testotter.spi.context.GenerationContextView;
import io.github.testotter.spi.policy.EffectiveConfigView;
import io.github.testotter.tck.ContextPolicyContract;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * The built-in {@code default} policy redacts secrets, applies the allowlist and passes the TCK.
 */
class DefaultContextPolicyTest extends ContextPolicyContract {

  private static final ContentOrigin ORIGIN =
      new ContentOrigin(ContentKind.SOURCE_FILE, Optional.empty());

  @Override
  protected ContextPolicy extension() {
    return new DefaultContextPolicy(
        List.of("ACME-[0-9]{4}"), DefaultContextPolicy.DEFAULT_ALLOWLIST);
  }

  private static String redact(final String text) {
    return new DefaultContextPolicy(List.of(), List.of()).transform(text, ORIGIN);
  }

  @Test
  void redactsAwsAccessKeys() {
    assertThat(redact("key AKIAABCDEFGHIJKLMNOP end")).isEqualTo("key [REDACTED] end");
    assertThat(redact("AKIAabcdefghijklmnop")).isEqualTo("AKIAabcdefghijklmnop");
  }

  @Test
  void redactsGenericSecretsAndKeepsTheKey() {
    assertThat(redact("password: hunter2\nSecret=s3 x\ntoken = abc;def\n"))
        .isEqualTo("password: [REDACTED]\nSecret=[REDACTED] x\ntoken = [REDACTED]\n");
    assertThat(redact("the password policy")).isEqualTo("the password policy");
  }

  @Test
  void redactsPrivateKeyBlocks() {
    final String text =
        """
        a
        -----BEGIN RSA PRIVATE KEY-----
        MIIB
        OgIB
        -----END RSA PRIVATE KEY-----
        b
        -----BEGIN PRIVATE KEY-----
        MIIE
        -----END PRIVATE KEY-----
        """;

    assertThat(redact(text)).isEqualTo("a\n[REDACTED]\nb\n[REDACTED]\n");
    assertThat(redact("-----BEGIN PUBLIC KEY-----\nMIIB\n-----END PUBLIC KEY-----"))
        .contains("MIIB");
  }

  @Test
  void redactsUserPatternsAndEveryContentKind() {
    final ContextPolicy policy = extension();

    for (final ContentKind kind : ContentKind.values()) {
      assertThat(
              policy.transform("ticket ACME-1234 here", new ContentOrigin(kind, Optional.empty())))
          .isEqualTo("ticket [REDACTED] here");
    }
  }

  @Test
  void admitsAllowlistedFilesAndAlwaysTheManagedTest() {
    final ContextPolicy policy = new DefaultContextPolicy(List.of(), List.of("src/main/java/**"));

    assertThat(policy.admitFile(Path.of("src/main/java/com/acme/A.java"), ContextPurpose.SUBJECT))
        .isEqualTo(FileDecision.allow());
    assertThat(
            policy.admitFile(Path.of("src/testotterSupport/java/S.java"), ContextPurpose.SUPPORT))
        .isEqualTo(
            FileDecision.deny(
                "src/testotterSupport/java/S.java is not in generate.contextAllowlist"));
    assertThat(
            policy.admitFile(Path.of("src/testotterTest/java/T.java"), ContextPurpose.MANAGED_TEST))
        .isEqualTo(FileDecision.allow());
    assertThat(policy.review(new GenerationContextView("specs/a.md", List.of(), List.of(), 1)))
        .isEqualTo(ContextDecision.allow());
  }

  @Test
  void invalidPatternsAndGlobsAreToe901() {
    final TestotterException pattern =
        catchThrowableOfType(
            TestotterException.class, () -> new DefaultContextPolicy(List.of("a("), List.of()));
    final TestotterException glob =
        catchThrowableOfType(
            TestotterException.class,
            () -> new DefaultContextPolicy(List.of(), List.of("/abs/**")));

    assertThat(pattern.code()).isEqualTo("TOE-901");
    assertThat(pattern).hasMessageStartingWith("invalid generate.redact pattern 'a(': ");
    assertThat(glob.code()).isEqualTo("TOE-901");
    assertThat(glob).hasMessageStartingWith("invalid generate.contextAllowlist entry: ");
  }

  @Test
  void isCreatedFromTheConfigurationView() {
    final ContextPolicy configured =
        DefaultContextPolicy.of(
            new EffectiveConfigView(
                Map.of("generate.redact", "X\\\\d{2\\,3}", "generate.contextAllowlist", "lib/**")));
    final ContextPolicy defaults = DefaultContextPolicy.of(new EffectiveConfigView(Map.of()));

    assertThat(configured.id()).isEqualTo("default");
    assertThat(configured.transform("X123 X1", ORIGIN)).isEqualTo("[REDACTED] X1");
    assertThat(configured.admitFile(Path.of("lib/A.java"), ContextPurpose.SUBJECT))
        .isEqualTo(FileDecision.allow());
    assertThat(
            defaults.admitFile(Path.of("src/testotterSupport/java/S.java"), ContextPurpose.SUPPORT))
        .isEqualTo(FileDecision.allow());
    assertThat(defaults.admitFile(Path.of("lib/A.java"), ContextPurpose.SUBJECT))
        .isInstanceOf(FileDecision.Deny.class);
  }
}
