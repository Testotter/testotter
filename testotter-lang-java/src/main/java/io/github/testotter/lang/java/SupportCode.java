package io.github.testotter.lang.java;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.SupportIndex;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The support code of a project (LLD §10.2): top-level types of the support sources annotated
 * {@code @TestotterSupport}, {@code @TestotterDriver} or {@code @TestotterProbe}, and the public
 * static methods of the other top-level types in packages ending {@code .support}. Each entry is
 * printed as canonical signature text (LLD §9.4).
 */
final class SupportCode {

  private final List<String> entries = new ArrayList<>();
  private final Map<String, String> drivers = new LinkedHashMap<>();
  private final Map<String, String> probes = new LinkedHashMap<>();

  private SupportCode() {}

  /** Scans the support source roots, in layout order and then by relative file path. */
  static SupportCode scan(final ProjectLayout layout) {
    final SupportCode code = new SupportCode();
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
      entries.add(text);
      driver.ifPresent(
          a -> drivers.putIfAbsent(Annotations.requiredValue(file, a, "@TestotterDriver"), text));
      probe.ifPresent(
          a -> probes.putIfAbsent(Annotations.requiredValue(file, a, "@TestotterProbe"), text));
    } else if (supportPackage) {
      final TypeDeclaration<?> statics = type.clone();
      statics.getMembers().removeIf(member -> !isPublicStaticMethod(member));
      if (!statics.getMembers().isEmpty()) {
        entries.add(printer.print(unit, statics));
      }
    }
  }

  private static boolean isPublicStaticMethod(final BodyDeclaration<?> member) {
    return member instanceof MethodDeclaration method && method.isPublic() && method.isStatic();
  }

  /** The canonical support index: every entry, separated by a blank line. */
  SupportIndex index() {
    final String text = String.join("\n", entries);
    return new SupportIndex(text, JavaLanguageAdapter.sha256(text));
  }

  /** The canonical text of a driver, by its {@code @TestotterDriver} name. */
  Optional<String> driver(final String name) {
    return Optional.ofNullable(drivers.get(name));
  }

  /** The canonical text of a probe, by its {@code @TestotterProbe} name. */
  Optional<String> probe(final String name) {
    return Optional.ofNullable(probes.get(name));
  }
}
