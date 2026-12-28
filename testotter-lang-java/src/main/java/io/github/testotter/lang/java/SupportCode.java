package io.github.testotter.lang.java;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.SubjectModel;
import io.github.testotter.spi.lang.SupportIndex;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The support code of a project (LLD §10.2): top-level types of the support sources annotated
 * {@code @TestotterSupport}, {@code @TestotterDriver} or {@code @TestotterProbe}, and the public
 * static methods of the other top-level types in packages ending {@code .support}. Each entry is
 * printed as canonical signature text (LLD §9.4).
 */
final class SupportCode {

  private final Path projectDir;
  private final List<String> entries = new ArrayList<>();
  private final Set<Path> files = new LinkedHashSet<>();
  private final Map<String, Entry> drivers = new LinkedHashMap<>();
  private final Map<String, Entry> probes = new LinkedHashMap<>();

  private SupportCode(final Path projectDir) {
    this.projectDir = projectDir;
  }

  /**
   * A driver or probe: its canonical text and its file, relative to the project directory.
   *
   * @param text the canonical text
   * @param file the source file
   */
  record Entry(String text, Path file) {}

  /** Scans the support source roots, in layout order and then by relative file path. */
  static SupportCode scan(final ProjectLayout layout) {
    final SupportCode code = new SupportCode(layout.projectDir());
    final SubjectPrinter printer = new SubjectPrinter();
    for (final Path root : layout.supportSources()) {
      for (final Path file : JavaSources.javaFiles(root)) {
        final CompilationUnit unit = JavaSources.parse(file, JavaSources.read(file));
        final boolean supportPackage =
            unit.getPackageDeclaration()
                .map(p -> ("." + p.getNameAsString()).endsWith(".support"))
                .orElse(false);
        for (final TypeDeclaration<?> type : unit.getTypes()) {
          code.add(file, unit, type, supportPackage, printer);
        }
      }
    }
    return code;
  }

  private void add(
      final Path file,
      final CompilationUnit unit,
      final TypeDeclaration<?> type,
      final boolean supportPackage,
      final SubjectPrinter printer) {
    final Optional<AnnotationExpr> driver = Annotations.find(type, "TestotterDriver");
    final Optional<AnnotationExpr> probe = Annotations.find(type, "TestotterProbe");
    if (driver.isPresent()
        || probe.isPresent()
        || Annotations.find(type, "TestotterSupport").isPresent()) {
      final String text = printer.print(unit, type);
      final Entry entry = new Entry(text, JavaLanguageAdapter.relative(projectDir, file));
      entries.add(text);
      files.add(entry.file());
      driver.ifPresent(
          a -> drivers.putIfAbsent(Annotations.requiredValue(file, a, "@TestotterDriver"), entry));
      probe.ifPresent(
          a -> probes.putIfAbsent(Annotations.requiredValue(file, a, "@TestotterProbe"), entry));
    } else if (supportPackage) {
      final TypeDeclaration<?> statics = type.clone();
      statics.getMembers().removeIf(member -> !isPublicStaticMethod(member));
      if (!statics.getMembers().isEmpty()) {
        entries.add(printer.print(unit, statics));
        files.add(JavaLanguageAdapter.relative(projectDir, file));
      }
    }
  }

  private static boolean isPublicStaticMethod(final BodyDeclaration<?> member) {
    return member instanceof MethodDeclaration method && method.isPublic() && method.isStatic();
  }

  /** The canonical support index: every entry, separated by a blank line, and its files. */
  SupportIndex index() {
    final String text = String.join("\n", entries);
    return new SupportIndex(text, JavaLanguageAdapter.sha256(text), List.copyOf(files));
  }

  /**
   * The integration subject of a spec: the driver, then each probe in spec order (LLD §9.4).
   *
   * @throws io.github.testotter.model.TestotterException {@code TOE-301} if the driver or a probe
   *     is missing or unknown
   */
  SubjectModel integrationSubject(final Spec spec) {
    final String driver =
        spec.driver()
            .orElseThrow(() -> JavaErrors.driverNotFound(spec.path() + " has no 'driver'"));
    final List<Entry> entries = new ArrayList<>();
    entries.add(
        driver(driver)
            .orElseThrow(() ->
                JavaErrors.driverNotFound(
                    "driver " + driver + " of " + spec.path() + " is not in the support sources")));
    for (final String probe : spec.probes()) {
      entries.add(
          probe(probe)
              .orElseThrow(() ->
                  JavaErrors.driverNotFound(
                      "probe " + probe + " of " + spec.path() + " is not in the support sources")));
    }
    final String text = String.join("\n", entries.stream().map(Entry::text).toList());
    final List<Path> files = entries.stream().map(Entry::file).distinct().toList();
    return new SubjectModel(text, JavaLanguageAdapter.sha256(text), files);
  }

  /** A driver, by its {@code @TestotterDriver} name. */
  Optional<Entry> driver(final String name) {
    return Optional.ofNullable(drivers.get(name));
  }

  /** A probe, by its {@code @TestotterProbe} name. */
  Optional<Entry> probe(final String name) {
    return Optional.ofNullable(probes.get(name));
  }
}
