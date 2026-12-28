package io.github.testotter.lang.java;

import io.github.testotter.model.Level;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.GeneratedFilePlan;
import java.nio.file.Path;

/** The managed test class planned for a spec (LLD §9.1, {@code planFile}). */
final class FilePlans {

  private FilePlans() {}

  /**
   * Plans the test class of a spec: front matter {@code testClass}, else {@code <subject
   * FQCN>SpecTest} for unit specs; the path is relative to the level's managed source root.
   *
   * @throws UnsupportedOperationException for an integration spec without {@code testClass}: its
   *     default name follows with T10.2
   */
  static GeneratedFilePlan plan(final Spec spec) {
    final String className =
        spec.testClass()
            .orElseGet(() -> {
              if (spec.level() == Level.INTEGRATION) {
                throw new UnsupportedOperationException(
                    "not implemented yet (T10.2): an integration spec needs 'testClass'");
              }
              return spec.subject()
                      .orElseThrow(
                          () -> JavaErrors.subjectNotFound(spec.path() + " has no 'subject'"))
                  + "SpecTest";
            });
    return new GeneratedFilePlan(Path.of(className.replace('.', '/') + ".java"), className);
  }
}
