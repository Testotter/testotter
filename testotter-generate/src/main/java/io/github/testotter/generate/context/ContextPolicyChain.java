package io.github.testotter.generate.context;

import io.github.testotter.spi.context.ContentOrigin;
import io.github.testotter.spi.context.ContextDecision;
import io.github.testotter.spi.context.ContextPolicy;
import io.github.testotter.spi.context.ContextPurpose;
import io.github.testotter.spi.context.FileDecision;
import io.github.testotter.spi.context.GenerationContextView;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The {@code ContextPolicy} chain (LLD §23.3): the built-in {@code default} policy first, then the
 * running extensions in their order. A file must be admitted by every policy, transforms run in
 * order, and the first {@code BLOCK} stops the unit.
 */
public final class ContextPolicyChain {

  private final List<ContextPolicy> policies;

  /**
   * Creates the chain.
   *
   * @param builtIn the built-in {@code default} policy
   * @param extensions the running context policy extensions, in {@code ExtensionRegistry} order
   */
  public ContextPolicyChain(
      final DefaultContextPolicy builtIn, final List<ContextPolicy> extensions) {
    final List<ContextPolicy> all = new ArrayList<>();
    all.add(builtIn);
    all.addAll(extensions);
    this.policies = List.copyOf(all);
  }

  /**
   * The policies in chain order.
   *
   * @return the policies, the built-in one first
   */
  public List<ContextPolicy> policies() {
    return policies;
  }

  /**
   * Asks every policy to admit a file.
   *
   * @param repoRelativePath the file, relative to the project
   * @param purpose why it is read
   * @return allow, or the first denial, its reason prefixed with the policy ID
   */
  public FileDecision admit(final Path repoRelativePath, final ContextPurpose purpose) {
    for (final ContextPolicy policy : policies) {
      if (policy.admitFile(repoRelativePath, purpose) instanceof FileDecision.Deny deny) {
        return FileDecision.deny("context policy " + policy.id() + ": " + deny.reason());
      }
    }
    return FileDecision.allow();
  }

  /**
   * Transforms content through every policy in order.
   *
   * @param content the content
   * @param origin where it comes from
   * @return the transformed text and how many policies changed it
   */
  public Redacted transform(final String content, final ContentOrigin origin) {
    String text = content;
    int redactions = 0;
    for (final ContextPolicy policy : policies) {
      final String next = policy.transform(text, origin);
      if (!next.equals(text)) {
        redactions++;
      }
      text = next;
    }
    return new Redacted(text, redactions);
  }

  /**
   * Asks every policy to review the assembled context.
   *
   * @param context the view of the context
   * @return allow, or the first block, its reason prefixed with the policy ID
   */
  public ContextDecision review(final GenerationContextView context) {
    for (final ContextPolicy policy : policies) {
      if (policy.review(context) instanceof ContextDecision.Block block) {
        return ContextDecision.block("context policy " + policy.id() + ": " + block.reason());
      }
    }
    return ContextDecision.allow();
  }
}
