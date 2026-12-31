package io.github.testotter.lang.java;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import io.github.testotter.lang.java.guardrail.ReferencedTypes;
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
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * The support code of a project (LLD §10.2): top-level types of the support sources annotated
 * {@code @TestotterSupport}, {@code @TestotterDriver} or {@code @TestotterProbe}, and the public
 * static methods of the other top-level types in packages ending {@code .support}. Each entry is
 * printed as canonical signature text (LLD §9.4). Types annotated {@code @TestotterFixtures} are
 * not in the index: their full source belongs to the subjects of the specs that name them.
 */
final class SupportCode {

  private final Path projectDir;
  private final List<Entry> entries = new ArrayList<>();
  private final Map<String, Entry> drivers = new LinkedHashMap<>();
  private final Map<String, Entry> probes = new LinkedHashMap<>();
  private final Map<String, Entry> fixtures = new LinkedHashMap<>();

  private SupportCode(final Path projectDir) {
    this.projectDir = projectDir;
  }

  /**
   * An entry of the support code: its text, its file, relative to the project directory, and the
   * types the text refers to.
   *
   * @param text the canonical text, or the full source of a fixtures class
   * @param file the source file
   * @param types the types the text refers to (LLD §23.10)
   */
  record Entry(String text, Path file, SortedSet<String> types) {

    Entry(final String text, final Path file) {
      this(text, file, ReferencedTypes.of(text));
    }
  }

  /** Scans the support source roots, in layout order and then by relative file path. */
  static SupportCode scan(final ProjectLayout layout) {
    final SupportCode code = new SupportCode(layout.projectDir());
    final SubjectPrinter printer = new SubjectPrinter();
    for (final Path root : layout.supportSources()) {
      for (final Path file : JavaSources.javaFiles(root)) {
        final String text = JavaSources.read(file);
        final CompilationUnit unit = JavaSources.parse(file, text);
        final boolean supportPackage =
            unit.getPackageDeclaration()
                .map(p -> ("." + p.getNameAsString()).endsWith(".support"))
                .orElse(false);
        for (final TypeDeclaration<?> type : unit.getTypes()) {
          code.add(file, text, unit, type, supportPackage, printer);
        }
      }
    }
    return code;
  }

  private void add(
      final Path file,
      final String source,
      final CompilationUnit unit,
      final TypeDeclaration<?> type,
      final boolean supportPackage,
      final SubjectPrinter printer) {
    final Path relative = JavaLanguageAdapter.relative(projectDir, file);
    final Optional<AnnotationExpr> fixture = Annotations.find(type, "TestotterFixtures");
    if (fixture.isPresent()) {
      final String name = Annotations.requiredValue(file, fixture.get(), "@TestotterFixtures");
      if (!fixtures.containsKey(name)) {
        fixtures.put(name, new Entry(source.replace('\r', '\n'), relative));
      }
      return;
    }
    final Optional<AnnotationExpr> driver = Annotations.find(type, "TestotterDriver");
    final Optional<AnnotationExpr> probe = Annotations.find(type, "TestotterProbe");
    if (driver.isPresent()
        || probe.isPresent()
        || Annotations.find(type, "TestotterSupport").isPresent()) {
      final Entry entry = new Entry(printer.print(unit, type), relative);
      entries.add(entry);
      driver.ifPresent(
          a -> drivers.putIfAbsent(Annotations.requiredValue(file, a, "@TestotterDriver"), entry));
      probe.ifPresent(
          a -> probes.putIfAbsent(Annotations.requiredValue(file, a, "@TestotterProbe"), entry));
    } else if (supportPackage) {
      final TypeDeclaration<?> statics = type.clone();
      statics.getMembers().removeIf(member -> !isPublicStaticMethod(member));
      if (!statics.getMembers().isEmpty()) {
        entries.add(new Entry(printer.print(unit, statics), relative));
      }
    }
  }

  private static boolean isPublicStaticMethod(final BodyDeclaration<?> member) {
    return member instanceof MethodDeclaration method && method.isPublic() && method.isStatic();
  }

  /** The canonical support index: every entry, separated by a blank line, and its files. */
  SupportIndex index() {
    final String text = String.join("\n", entries.stream().map(Entry::text).toList());
    final Set<Path> files = new LinkedHashSet<>();
    entries.forEach(entry -> files.add(entry.file()));
    return new SupportIndex(
        text, JavaLanguageAdapter.sha256(text), List.copyOf(files), types(entries));
  }

  /**
   * The integration subject of a spec: the driver, then each probe in spec order, then the full
   * source of each fixtures class in spec order (LLD §9.4).
   *
   * @throws io.github.testotter.model.TestotterException {@code TOE-301} if the driver, a probe or
   *     a fixtures class is missing or unknown
   */
  SubjectModel integrationSubject(final Spec spec) {
    final String driver =
        spec.driver()
            .orElseThrow(() -> JavaErrors.driverNotFound(spec.path() + " has no 'driver'"));
    final List<Entry> parts = new ArrayList<>();
    parts.add(
        driver(driver)
            .orElseThrow(() ->
                JavaErrors.driverNotFound(
                    "driver " + driver + " of " + spec.path() + " is not in the support sources")));
    for (final String probe : spec.probes()) {
      parts.add(
          probe(probe)
              .orElseThrow(() ->
                  JavaErrors.driverNotFound(
                      "probe " + probe + " of " + spec.path() + " is not in the support sources")));
    }
    for (final String name : spec.fixtures()) {
      parts.add(
          fixtures(name)
              .orElseThrow(() ->
                  JavaErrors.driverNotFound(
                      "fixtures "
                          + name
                          + " of "
                          + spec.path()
                          + " are not in the support sources")));
    }
    final String text = String.join("\n", parts.stream().map(Entry::text).toList());
    final List<Path> files = parts.stream().map(Entry::file).distinct().toList();
    return new SubjectModel(text, JavaLanguageAdapter.sha256(text), files, types(parts));
  }

  private static List<String> types(final List<Entry> entries) {
    final SortedSet<String> types = new TreeSet<>();
    entries.forEach(entry -> types.addAll(entry.types()));
    return List.copyOf(types);
  }

  /** A driver, by its {@code @TestotterDriver} name. */
  Optional<Entry> driver(final String name) {
    return Optional.ofNullable(drivers.get(name));
  }

  /** A probe, by its {@code @TestotterProbe} name. */
  Optional<Entry> probe(final String name) {
    return Optional.ofNullable(probes.get(name));
  }

  /** A fixtures class, by its {@code @TestotterFixtures} name. */
  Optional<Entry> fixtures(final String name) {
    return Optional.ofNullable(fixtures.get(name));
  }
}
