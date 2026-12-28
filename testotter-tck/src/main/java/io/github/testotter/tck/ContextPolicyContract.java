package io.github.testotter.tck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.context.ContentKind;
import io.github.testotter.spi.context.ContentOrigin;
import io.github.testotter.spi.context.ContextPolicy;
import io.github.testotter.spi.context.ContextPurpose;
import io.github.testotter.spi.context.FileDecision;
import io.github.testotter.spi.context.GenerationContextView;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Contract for a {@link ContextPolicy} (LLD §29): {@code transform} is idempotent and handles empty
 * and binary content; file decisions never widen an earlier denial, so asking again, on the same or
 * a new instance, gives the same answer; {@code review} answers every view.
 */
// The checks are public: they are API that extension projects inherit from another package.
@SuppressWarnings("PMD.JUnitJupiterTestShouldBePackagePrivate")
public abstract class ContextPolicyContract extends ExtensionContract<ContextPolicy> {

  /** Creates the contract. */
  protected ContextPolicyContract() {
    super();
  }

  /**
   * Returns the context policy under test.
   *
   * @return the context policy under test
   */
  @Override
  protected abstract ContextPolicy extension();

  /**
   * Returns the files whose admission is checked, relative to the repository.
   *
   * @return by default a subject, a support file, a managed test and a file outside the sources
   */
  protected List<Path> samplePaths() {
    return List.of(
        Path.of("src/main/java/com/example/Refund.java"),
        Path.of("src/testotterSupport/java/com/example/support/Money.java"),
        Path.of("src/testotterTest/java/com/example/RefundSpecTest.java"),
        Path.of("secrets/prod.env"));
  }

  /**
   * Returns the contents whose transformation is checked.
   *
   * @return by default plain source, text with secrets and a private key block
   */
  protected List<String> sampleContents() {
    return List.of(
        "class Refund {}\n",
        "password = hunter2\naws_key: AKIAABCDEFGHIJKLMNOP\ntoken=abc\n",
        "-----BEGIN RSA PRIVATE KEY-----\nMIIBOgIBAAJBAK\n-----END RSA PRIVATE KEY-----\n");
  }

  /** Every file decision is the same when asked again, on the same and on a new instance. */
  @Test
  public void fileDecisionsAreStable() {
    final ContextPolicy first = initialised();
    final List<FileDecision> decisions = decisions(first);
    assertThat(decisions).as("file decisions").doesNotContainNull();
    assertThat(decisions(first)).as("repeated file decisions").isEqualTo(decisions);
    assertThat(decisions(initialised()))
        .as("file decisions of a new instance")
        .isEqualTo(decisions);
  }

  /** Transforming twice gives the same text as transforming once, for every content kind. */
  @Test
  public void transformIsIdempotent() {
    final ContextPolicy policy = initialised();
    final List<String> contents = new ArrayList<>(sampleContents());
    contents.add("");
    contents.add(binaryContent());
    for (final String content : contents) {
      for (final ContentKind kind : ContentKind.values()) {
        final ContentOrigin origin = new ContentOrigin(kind, Optional.empty());
        final String once = policy.transform(content, origin);
        assertThat(once).as("transform of %s content", kind).isNotNull();
        assertThat(policy.transform(once, origin))
            .as("second transform of %s", kind)
            .isEqualTo(once);
      }
    }
  }

  /** Empty and binary content are transformed without failing. */
  @Test
  public void handlesEmptyAndBinaryContent() {
    final ContextPolicy policy = initialised();
    final ContentOrigin origin =
        new ContentOrigin(ContentKind.SOURCE_FILE, Optional.of(samplePaths().get(0)));
    assertThatCode(() -> policy.transform("", origin))
        .as("empty content")
        .doesNotThrowAnyException();
    assertThatCode(() -> policy.transform(binaryContent(), origin))
        .as("binary content")
        .doesNotThrowAnyException();
  }

  /** {@code review} answers an empty and a populated view. */
  @Test
  public void reviewAnswersEveryView() {
    final ContextPolicy policy = initialised();
    assertThat(policy.review(new GenerationContextView("specs/refund.md", List.of(), List.of(), 0)))
        .as("review of an empty view")
        .isNotNull();
    assertThat(
            policy.review(
                new GenerationContextView(
                    "specs/refund.md", List.of(new ClauseId("REFUND-001")), samplePaths(), 4096)))
        .as("review of a populated view")
        .isNotNull();
  }

  /** Every byte value decoded as ISO-8859-1, so the text holds control and NUL characters. */
  private static String binaryContent() {
    final byte[] bytes = new byte[256];
    for (int i = 0; i < bytes.length; i++) {
      bytes[i] = (byte) i;
    }
    return new String(bytes, StandardCharsets.ISO_8859_1);
  }

  private List<FileDecision> decisions(final ContextPolicy policy) {
    final List<FileDecision> decisions = new ArrayList<>();
    for (final Path path : samplePaths()) {
      for (final ContextPurpose purpose : ContextPurpose.values()) {
        decisions.add(policy.admitFile(path, purpose));
      }
    }
    return decisions;
  }

  private ContextPolicy initialised() {
    final ContextPolicy policy = extension();
    policy.init(new ExtensionContext(policy.id(), Map.of()));
    return policy;
  }
}
