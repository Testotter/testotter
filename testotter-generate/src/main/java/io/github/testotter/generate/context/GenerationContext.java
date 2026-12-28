package io.github.testotter.generate.context;

import io.github.testotter.core.steering.EffectiveSteering;
import io.github.testotter.generate.Budget;
import io.github.testotter.model.Clause;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.SubjectModel;
import io.github.testotter.spi.lang.SupportIndex;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What the agent sees for one generation unit, after the context policies (LLD §10.2). Every text
 * is already transformed by the policy chain; hashes are those of the original inputs.
 *
 * @param spec the spec
 * @param targets the clauses to implement, by clause ID
 * @param steering the effective steering, its rendered text transformed
 * @param subject the subject (or driver and probes), its canonical text transformed
 * @param support the support index, its canonical text transformed
 * @param existingClassSource the managed test class, transformed, if it exists
 * @param budget the run's budget
 * @param files the admitted files, relative to the project, in reading order
 * @param redactions how many policy transforms changed a text of the context
 */
public record GenerationContext(
    Spec spec,
    List<Clause> targets,
    EffectiveSteering steering,
    SubjectModel subject,
    SupportIndex support,
    Optional<String> existingClassSource,
    Budget budget,
    List<Path> files,
    int redactions) {
  /** Rejects missing components and copies the collections. */
  public GenerationContext {
    Objects.requireNonNull(spec, "spec");
    targets = List.copyOf(targets);
    Objects.requireNonNull(steering, "steering");
    Objects.requireNonNull(subject, "subject");
    Objects.requireNonNull(support, "support");
    Objects.requireNonNull(existingClassSource, "existingClassSource");
    Objects.requireNonNull(budget, "budget");
    files = List.copyOf(files);
  }

  /**
   * The size of the context texts: steering, subject, support and existing class.
   *
   * @return the number of characters
   */
  public long contentChars() {
    return (long) steering.renderedMarkdown().length()
        + subject.canonicalText().length()
        + support.canonicalText().length()
        + existingClassSource.map(String::length).orElse(0);
  }
}
