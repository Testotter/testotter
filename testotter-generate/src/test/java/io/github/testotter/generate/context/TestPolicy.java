package io.github.testotter.generate.context;

import io.github.testotter.spi.context.ContentOrigin;
import io.github.testotter.spi.context.ContextDecision;
import io.github.testotter.spi.context.ContextPolicy;
import io.github.testotter.spi.context.ContextPurpose;
import io.github.testotter.spi.context.FileDecision;
import io.github.testotter.spi.context.GenerationContextView;
import java.nio.file.Path;
import java.util.Optional;

/**
 * An organization policy for tests: denies one file, appends a marker and may block the context.
 *
 * @param id the policy ID
 * @param deniedFile the file it denies, if any
 * @param marker the text {@code transform} appends once
 * @param block the reason it blocks every context, if any
 */
record TestPolicy(String id, Optional<Path> deniedFile, String marker, Optional<String> block)
    implements ContextPolicy {

  static TestPolicy appending(final String id, final String marker) {
    return new TestPolicy(id, Optional.empty(), marker, Optional.empty());
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  @Override
  public FileDecision admitFile(final Path repoRelativePath, final ContextPurpose purpose) {
    return deniedFile.filter(repoRelativePath::equals).isPresent()
        ? FileDecision.deny("classified")
        : FileDecision.allow();
  }

  @Override
  public String transform(final String content, final ContentOrigin origin) {
    return marker.isEmpty() || content.contains(marker) ? content : content + marker;
  }

  @Override
  public ContextDecision review(final GenerationContextView context) {
    return block.map(ContextDecision::block).orElse(ContextDecision.allow());
  }
}
