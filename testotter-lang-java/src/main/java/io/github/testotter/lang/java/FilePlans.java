package io.github.testotter.lang.java;

import io.github.testotter.model.Level;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.FilePlanSettings;
import io.github.testotter.spi.lang.GeneratedFilePlan;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import javax.lang.model.SourceVersion;

/** The managed test class planned for a spec (LLD §9.1, {@code planFile}). */
final class FilePlans {

  private static final String SUFFIX = "SpecTest";
  private static final String MD = ".md";

  private FilePlans() {}

  /**
   * Plans the test class of a spec: front matter {@code testClass}, else {@code <subject
   * FQCN>SpecTest} for a unit spec, or {@code <integrationPackage>[.<directories below the spec
   * root>].<PascalCase file name>SpecTest} for an integration spec. The path is relative to the
   * level's managed source root.
   *
   * @throws io.github.testotter.model.TestotterException {@code TOE-301} for a unit spec without
   *     {@code subject}; {@code TOE-303} for an integration spec without {@code testClass} whose
   *     class cannot be named
   */
  static GeneratedFilePlan plan(final Spec spec, final FilePlanSettings settings) {
    final String className =
        spec.testClass()
            .orElseGet(() ->
                spec.level() == Level.INTEGRATION
                    ? integrationClass(spec, settings)
                    : spec.subject()
                            .orElseThrow(
                                () -> JavaErrors.subjectNotFound(spec.path() + " has no 'subject'"))
                        + SUFFIX);
    return new GeneratedFilePlan(Path.of(className.replace('.', '/') + ".java"), className);
  }

  private static String integrationClass(final Spec spec, final FilePlanSettings settings) {
    final String path = JavaSources.slashes(spec.path());
    final String integrationPackage =
        settings
            .integrationPackage()
            .orElseThrow(() ->
                JavaErrors.noTestClass(
                    "integration spec "
                        + path
                        + " has no 'testClass' and generate.integrationPackage is not set"));
    if (!SourceVersion.isName(integrationPackage, SourceVersion.RELEASE_21)) {
      throw JavaErrors.noTestClass(
          "generate.integrationPackage '"
              + integrationPackage
              + "' is not a valid Java package name, so integration spec "
              + path
              + " has no test class");
    }
    final String below =
        root(path, settings.specRoots())
            .map(root -> path.substring(root.length() + 1))
            .orElseThrow(() ->
                JavaErrors.noTestClass(
                    "integration spec "
                        + path
                        + " is not below a spec root "
                        + settings.specRoots()));
    final List<String> parts = new ArrayList<>(List.of(integrationPackage));
    final List<String> segments = Arrays.asList(below.split("/", -1));
    for (final String directory : segments.subList(0, segments.size() - 1)) {
      if (!SourceVersion.isName(directory, SourceVersion.RELEASE_21) || directory.contains(".")) {
        throw JavaErrors.noTestClass(
            "the directory '"
                + directory
                + "' of integration spec "
                + path
                + " is not a valid Java package name");
      }
      parts.add(directory);
    }
    final String words = pascalCase(segments.get(segments.size() - 1));
    final String simpleName = words + SUFFIX;
    if (words.isEmpty() || !SourceVersion.isName(simpleName, SourceVersion.RELEASE_21)) {
      throw JavaErrors.noTestClass(
          "the file name of integration spec " + path + " gives no valid Java class name");
    }
    parts.add(simpleName);
    return String.join(".", parts);
  }

  /** The longest spec root that contains the path. */
  private static Optional<String> root(final String path, final List<String> roots) {
    String best = null;
    for (final String root : roots) {
      final String trimmed = withoutTrailingSlashes(root.replace('\\', '/'));
      if (path.startsWith(trimmed + "/") && (best == null || trimmed.length() > best.length())) {
        best = trimmed;
      }
    }
    return Optional.ofNullable(best);
  }

  /** The path without its trailing {@code /} characters. */
  private static String withoutTrailingSlashes(final String path) {
    int end = path.length();
    while (end > 0 && path.charAt(end - 1) == '/') {
      end--;
    }
    return path.substring(0, end);
  }

  /** {@code shipment-api.md} → {@code ShipmentApi}: words split at every other character. */
  private static String pascalCase(final String fileName) {
    final String base =
        fileName.endsWith(MD) ? fileName.substring(0, fileName.length() - MD.length()) : fileName;
    final StringBuilder name = new StringBuilder();
    boolean start = true;
    for (int i = 0; i < base.length(); i++) {
      final char c = base.charAt(i);
      if (Character.isLetterOrDigit(c)) {
        name.append(start ? Character.toUpperCase(c) : c);
        start = false;
      } else {
        start = true;
      }
    }
    return name.toString();
  }
}
