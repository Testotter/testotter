package io.github.testotter.tck.trivial;

import io.github.testotter.spi.context.ContentOrigin;
import io.github.testotter.spi.context.ContextDecision;
import io.github.testotter.spi.context.ContextPolicy;
import io.github.testotter.spi.context.ContextPurpose;
import io.github.testotter.spi.context.FileDecision;
import io.github.testotter.spi.context.GenerationContextView;
import io.github.testotter.tck.ContextPolicyContract;
import java.nio.file.Path;

/** A trivial context policy passes {@link ContextPolicyContract}. */
class TrivialContextPolicyTest extends ContextPolicyContract {

  @Override
  protected ContextPolicy extension() {
    return new Trivial();
  }

  private static final class Trivial implements ContextPolicy {
    @Override
    public String id() {
      return "trivial-context-policy";
    }

    @Override
    public String spiRange() {
      return "[0.1,1.0)";
    }

    @Override
    public FileDecision admitFile(final Path repoRelativePath, final ContextPurpose purpose) {
      return FileDecision.allow();
    }

    @Override
    public String transform(final String content, final ContentOrigin origin) {
      return content;
    }

    @Override
    public ContextDecision review(final GenerationContextView context) {
      return ContextDecision.allow();
    }
  }
}
