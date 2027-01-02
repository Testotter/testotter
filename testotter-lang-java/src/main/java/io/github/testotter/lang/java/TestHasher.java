package io.github.testotter.lang.java;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.Name;
import com.github.javaparser.ast.expr.SimpleName;
import com.github.javaparser.printer.DefaultPrettyPrinter;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * {@code testHash} and {@code fixtureHash} over normalized syntax trees (LLD §9.3): comments and
 * {@code @DisplayName} are dropped and the code is printed with a fixed configuration, so
 * formatting-only edits keep the hash and token edits change it.
 */
final class TestHasher {

  private final DefaultPrettyPrinter printer = SubjectPrinter.printer();

  /** Hashes a test method and the imports it uses. */
  String testHash(final DiscoveredTest test) {
    final CompilationUnit unit = JavaSources.parse(test.file(), JavaSources.read(test.file()));
    final MethodDeclaration method = method(unit, test).clone();
    removeDisplayNames(method);
    final Set<String> used = new HashSet<>();
    method.findAll(SimpleName.class).forEach(n -> used.add(n.getIdentifier()));
    method.findAll(Name.class).forEach(n -> used.add(n.getIdentifier()));
    final List<String> imports =
        imports(unit, i -> i.isAsterisk() || used.contains(i.getName().getIdentifier()));
    return JavaLanguageAdapter.sha256(String.join("", imports) + printer.print(method));
  }

  /**
   * Finds a discovered test method by its name and start line.
   *
   * @throws io.github.testotter.model.TestotterException {@code TOE-302} if the file changed and
   *     the method is no longer there
   */
  static MethodDeclaration method(final CompilationUnit unit, final DiscoveredTest test) {
    final String name = test.id().substring(test.id().indexOf('#') + 1);
    return unit
        .findAll(
            MethodDeclaration.class,
            m ->
                m.getNameAsString().equals(name)
                    && Annotations.begin(m) == test.range().startLine())
        .stream()
        .findFirst()
        .orElseThrow(() ->
            JavaErrors.unparseableSource(
                JavaSources.slashes(test.file()),
                "test " + test.id() + " is not at line " + test.range().startLine(),
                null));
  }

  /** Hashes a managed test class without its clause methods, with all its imports. */
  String fixtureHash(final Path testClassFile) {
    final CompilationUnit unit = JavaSources.parse(testClassFile, JavaSources.read(testClassFile));
    final StringBuilder text = new StringBuilder();
    imports(unit, i -> true).forEach(text::append);
    return JavaLanguageAdapter.sha256(text + fixture(unit));
  }

  /**
   * The normalized types of a managed test class without its clause methods and imports: two
   * classes have the same fixture code if and only if these texts are equal (LLD §10.6).
   */
  String fixture(final CompilationUnit parsed) {
    final CompilationUnit unit = parsed.clone();
    unit.findAll(MethodDeclaration.class, m -> Annotations.find(m, "TestotterClause").isPresent())
        .forEach(Node::remove);
    final StringBuilder text = new StringBuilder();
    for (final TypeDeclaration<?> type : unit.getTypes()) {
      removeDisplayNames(type);
      text.append(printer.print(type)).append('\n');
    }
    return text.toString();
  }

  private static void removeDisplayNames(final Node node) {
    node.findAll(AnnotationExpr.class, a -> "DisplayName".equals(a.getName().getIdentifier()))
        .forEach(Node::remove);
  }

  /** The selected imports as sorted {@code import …;\n} lines. */
  private List<String> imports(
      final CompilationUnit unit, final Predicate<ImportDeclaration> selected) {
    return unit.getImports().stream()
        .filter(selected)
        .map(i -> printer.print(i).strip() + "\n")
        .sorted()
        .toList();
  }
}
