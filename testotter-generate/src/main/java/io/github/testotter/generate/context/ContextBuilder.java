package io.github.testotter.generate.context;

import io.github.testotter.core.steering.EffectiveSteering;
import io.github.testotter.generate.Budget;
import io.github.testotter.generate.GenerateErrors;
import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.generate.plan.PlannedClause;
import io.github.testotter.spi.context.ContentKind;
import io.github.testotter.spi.context.ContentOrigin;
import io.github.testotter.spi.context.ContextDecision;
import io.github.testotter.spi.context.ContextPurpose;
import io.github.testotter.spi.context.FileDecision;
import io.github.testotter.spi.context.GenerationContextView;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.SubjectModel;
import io.github.testotter.spi.lang.SupportIndex;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Builds the {@link GenerationContext} of a unit through the {@link ContextPolicyChain} (LLD
 * §10.2): every file the context reads is admitted by all policies, every text is transformed, and
 * the assembled context is reviewed. A denial or a block stops the unit.
 */
public final class ContextBuilder {

  private final LanguageAdapter adapter;
  private final ProjectLayout layout;
  private final ContextPolicyChain chain;

  /**
   * Creates the builder.
   *
   * @param adapter the language adapter
   * @param layout the project layout
   * @param chain the context policy chain
   */
  public ContextBuilder(
      final LanguageAdapter adapter, final ProjectLayout layout, final ContextPolicyChain chain) {
    this.adapter = adapter;
    this.layout = layout;
    this.chain = chain;
  }

  /**
   * Builds the context of a unit.
   *
   * @param unit the unit
   * @param steering the effective steering of the spec
   * @param budget the run's budget
   * @return the context, or the reason the unit is blocked
   * @throws io.github.testotter.model.TestotterException {@code TOE-902} if the managed test class
   *     cannot be read; the adapter's errors for the subject and support
   */
  public ContextResult build(
      final GenerationUnit unit, final EffectiveSteering steering, final Budget budget) {
    final Assembly assembly = new Assembly();
    final SubjectModel subject = adapter.describeSubject(unit.spec(), layout);
    final SupportIndex support = adapter.indexSupport(layout);
    final Optional<Path> existing = unit.existingClass().map(this::relative);
    final Optional<String> denied =
        assembly
            .admit(subject.files(), ContextPurpose.SUBJECT)
            .or(() -> assembly.admit(support.files(), ContextPurpose.SUPPORT))
            .or(() -> assembly.admit(existing.stream().toList(), ContextPurpose.MANAGED_TEST));
    if (denied.isPresent()) {
      return new ContextResult.Blocked(denied.get());
    }
    final GenerationContext context =
        new GenerationContext(
            unit.spec(),
            unit.targets().stream().map(PlannedClause::clause).toList(),
            new EffectiveSteering(
                steering.sets(),
                assembly.transform(
                    steering.renderedMarkdown(), ContentKind.STEERING, Optional.empty()),
                steering.hash()),
            new SubjectModel(
                assembly.transform(
                    subject.canonicalText(), ContentKind.SOURCE_FILE, first(subject.files())),
                subject.hash(),
                subject.files(),
                subject.types()),
            new SupportIndex(
                assembly.transform(
                    support.canonicalText(), ContentKind.SOURCE_FILE, first(support.files())),
                support.hash(),
                support.files(),
                support.types()),
            existing.map(
                file -> assembly.transform(read(file), ContentKind.SOURCE_FILE, Optional.of(file))),
            budget,
            assembly.files,
            assembly.redactions);
    final ContextDecision review =
        chain.review(
            new GenerationContextView(
                unit.specPath(),
                context.targets().stream().map(io.github.testotter.model.Clause::id).toList(),
                context.files(),
                context.contentChars()));
    return review instanceof ContextDecision.Block block
        ? new ContextResult.Blocked(block.reason())
        : new ContextResult.Built(context);
  }

  private static Optional<Path> first(final List<Path> files) {
    return files.stream().findFirst();
  }

  private Path relative(final Path file) {
    final Path dir = layout.projectDir().toAbsolutePath().normalize();
    return dir.relativize(dir.resolve(file).toAbsolutePath().normalize());
  }

  private String read(final Path file) {
    try {
      return Files.readString(layout.projectDir().resolve(file), StandardCharsets.UTF_8)
          .replace("\r\n", "\n")
          .replace('\r', '\n');
    } catch (IOException e) {
      throw GenerateErrors.unreadable(file.toString().replace('\\', '/'), e);
    }
  }

  /** The admitted files and the redaction count of one context. */
  private final class Assembly {
    private final List<Path> files = new ArrayList<>();
    private int redactions;

    /** Admits files in order; returns the first denial's reason. */
    Optional<String> admit(final List<Path> candidates, final ContextPurpose purpose) {
      for (final Path file : candidates) {
        if (chain.admit(file, purpose) instanceof FileDecision.Deny deny) {
          return Optional.of(deny.reason());
        }
        if (!files.contains(file)) {
          files.add(file);
        }
      }
      return Optional.empty();
    }

    String transform(final String text, final ContentKind kind, final Optional<Path> file) {
      final Redacted redacted = chain.transform(text, new ContentOrigin(kind, file));
      redactions += redacted.redactions();
      return redacted.text();
    }
  }
}
