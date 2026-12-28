package io.github.testotter.generate.context;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.context.ContentKind;
import io.github.testotter.spi.context.ContentOrigin;
import io.github.testotter.spi.context.ContextDecision;
import io.github.testotter.spi.context.ContextPurpose;
import io.github.testotter.spi.context.FileDecision;
import io.github.testotter.spi.context.GenerationContextView;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Files need every policy's admission, transforms run in order, the first block stops. */
class ContextPolicyChainTest {

  private static final Path SUBJECT = Path.of("src/main/java/com/acme/A.java");
  private static final GenerationContextView VIEW =
      new GenerationContextView("specs/a.md", List.of(), List.of(SUBJECT), 10);

  private static DefaultContextPolicy builtIn() {
    return new DefaultContextPolicy(List.of(), DefaultContextPolicy.DEFAULT_ALLOWLIST);
  }

  @Test
  void theBuiltInPolicyComesFirst() {
    final TestPolicy org = TestPolicy.appending("org-policy", "");

    assertThat(new ContextPolicyChain(builtIn(), List.of(org)).policies())
        .extracting(policy -> policy.id())
        .containsExactly("default", "org-policy");
  }

  @Test
  void aFileNeedsTheAdmissionOfEveryPolicy() {
    final ContextPolicyChain chain =
        new ContextPolicyChain(
            builtIn(),
            List.of(
                TestPolicy.appending("org-a", ""),
                new TestPolicy("org-b", Optional.of(SUBJECT), "", Optional.empty())));

    assertThat(chain.admit(SUBJECT, ContextPurpose.SUBJECT))
        .isEqualTo(FileDecision.deny("context policy org-b: classified"));
    assertThat(chain.admit(Path.of("src/main/java/B.java"), ContextPurpose.SUBJECT))
        .isEqualTo(FileDecision.allow());
    assertThat(chain.admit(Path.of("etc/prod.env"), ContextPurpose.SUBJECT))
        .isEqualTo(
            FileDecision.deny(
                "context policy default: etc/prod.env is not in generate.contextAllowlist"));
  }

  @Test
  void transformsRunInOrderAndCountChanges() {
    final ContextPolicyChain chain =
        new ContextPolicyChain(
            builtIn(),
            List.of(TestPolicy.appending("org-a", "<a>"), TestPolicy.appending("org-b", "<b>")));
    final ContentOrigin origin = new ContentOrigin(ContentKind.STEERING, Optional.empty());

    assertThat(chain.transform("password=x", origin))
        .isEqualTo(new Redacted("password=[REDACTED]<a><b>", 3));
    assertThat(chain.transform("plain<a><b>", origin)).isEqualTo(new Redacted("plain<a><b>", 0));
  }

  @Test
  void theFirstBlockStopsTheReview() {
    final ContextPolicyChain chain =
        new ContextPolicyChain(
            builtIn(),
            List.of(
                new TestPolicy("org-a", Optional.empty(), "", Optional.of("restricted data")),
                new TestPolicy("org-b", Optional.empty(), "", Optional.of("other"))));

    assertThat(chain.review(VIEW))
        .isEqualTo(ContextDecision.block("context policy org-a: restricted data"));
    assertThat(new ContextPolicyChain(builtIn(), List.of()).review(VIEW))
        .isEqualTo(ContextDecision.allow());
  }
}
