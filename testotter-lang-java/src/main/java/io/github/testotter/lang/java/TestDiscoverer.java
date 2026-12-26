package io.github.testotter.lang.java;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.nodeTypes.NodeWithAnnotations;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Pending;
import io.github.testotter.model.SourceRange;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.DiscoveryProblem;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.TestDiscovery;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Finds the test methods of the managed and hand-written test source sets (LLD §9.2) and the {@code
 * TOL020} problems of their {@code @TestotterExempt} and {@code @TestotterPending} annotations.
 */
final class TestDiscoverer {

  private static final Set<String> TEST_ANNOTATIONS =
      Set.of("Test", "ParameterizedTest", "RepeatedTest", "TestFactory", "TestTemplate");

  private static final String TOL020 = "TOL020";

  private final List<DiscoveredTest> tests = new ArrayList<>();
  private final List<DiscoveryProblem> problems = new ArrayList<>();

  private TestDiscoverer() {}

  /** Discovers the tests of the managed, then the hand-written test source roots. */
  static TestDiscovery discover(final ProjectLayout layout) {
    final TestDiscoverer discoverer = new TestDiscoverer();
    layout.managedTestSources().forEach(root -> discoverer.scanRoot(root, true));
    layout.handWrittenTestSources().forEach(root -> discoverer.scanRoot(root, false));
    return new TestDiscovery(discoverer.tests, discoverer.problems);
  }

  /**
   * Where a type is declared.
   *
   * @param file the source file
   * @param managed whether the file is in managed sources
   * @param specPath the {@code @TestotterSpec} of the top-level class
   */
  private record Scope(Path file, boolean managed, Optional<String> specPath) {}

  private void scanRoot(final Path root, final boolean managed) {
    for (final Path file : JavaSources.javaFiles(root)) {
      final CompilationUnit unit = JavaSources.parse(file, JavaSources.read(file));
      final String prefix =
          unit.getPackageDeclaration().map(p -> p.getNameAsString() + ".").orElse("");
      for (final TypeDeclaration<?> type : unit.getTypes()) {
        final Optional<String> specPath =
            Annotations.find(type, "TestotterSpec")
                .map(spec -> identity(file, spec, "@TestotterSpec"));
        scanType(
            new Scope(file, managed, specPath),
            type,
            prefix + type.getNameAsString(),
            Optional.empty());
      }
    }
  }

  private void scanType(
      final Scope scope,
      final TypeDeclaration<?> type,
      final String binaryName,
      final Optional<String> outerExempt) {
    final Optional<String> classExempt = exempt(scope.file(), type).or(() -> outerExempt);
    for (final BodyDeclaration<?> member : type.getMembers()) {
      if (member instanceof MethodDeclaration method && isTest(method)) {
        tests.add(test(scope, method, binaryName, classExempt));
      } else if (member instanceof TypeDeclaration<?> nested) {
        scanType(scope, nested, binaryName + "$" + nested.getNameAsString(), classExempt);
      }
    }
  }

  private DiscoveredTest test(
      final Scope scope,
      final MethodDeclaration method,
      final String binaryName,
      final Optional<String> classExempt) {
    final Optional<ClauseId> clause =
        Annotations.find(method, "TestotterClause")
            .map(a -> clauseId(scope.file(), a, identity(scope.file(), a, "@TestotterClause")));
    final Optional<String> exemptReason = exempt(scope.file(), method).or(() -> classExempt);
    return new DiscoveredTest(
        binaryName + "#" + method.getNameAsString(),
        scope.file(),
        new SourceRange(Annotations.begin(method), method.getEnd().orElseThrow().line),
        scope.managed(),
        clause,
        scope.specPath(),
        exemptReason,
        pending(scope.file(), method));
  }

  private static boolean isTest(final MethodDeclaration method) {
    return method.getAnnotations().stream()
        .anyMatch(a -> TEST_ANNOTATIONS.contains(a.getName().getIdentifier()));
  }

  private Optional<String> exempt(final Path file, final NodeWithAnnotations<?> node) {
    return Annotations.find(node, "TestotterExempt")
        .map(a -> {
          final String reason = Annotations.text(a, "reason").orElse("");
          if (reason.isBlank()) {
            report(file, a, "@TestotterExempt needs a non-empty reason literal");
          }
          return reason;
        });
  }

  private Optional<Pending> pending(final Path file, final MethodDeclaration method) {
    final Optional<AnnotationExpr> found = Annotations.find(method, "TestotterPending");
    if (found.isEmpty()) {
      return Optional.empty();
    }
    final AnnotationExpr pending = found.get();
    final String ticket = Annotations.text(pending, "ticket").orElse("");
    if (ticket.isBlank()) {
      report(file, pending, "@TestotterPending needs a non-empty ticket literal");
    }
    final String until = Annotations.text(pending, "until").orElse("");
    try {
      return Optional.of(new Pending(ticket, LocalDate.parse(until)));
    } catch (DateTimeParseException e) {
      report(
          file,
          pending,
          "@TestotterPending has an invalid until date '" + until + "', expected YYYY-MM-DD");
      return Optional.empty();
    }
  }

  private void report(final Path file, final Node node, final String message) {
    problems.add(new DiscoveryProblem(TOL020, file, Annotations.begin(node), message));
  }

  private static ClauseId clauseId(final Path file, final AnnotationExpr clause, final String id) {
    if (!ClauseId.isValid(id)) {
      throw JavaErrors.unparseable(
          JavaSources.slashes(file),
          "invalid @TestotterClause ID '" + id + "' at line " + Annotations.begin(clause),
          null);
    }
    return new ClauseId(id);
  }

  /** Reads the value of an annotation that identifies a spec or clause; it must be a literal. */
  private static String identity(
      final Path file, final AnnotationExpr annotation, final String name) {
    return Annotations.text(annotation, "value")
        .orElseThrow(() ->
            JavaErrors.unparseable(
                JavaSources.slashes(file),
                name + " at line " + Annotations.begin(annotation) + " needs a string literal",
                null));
  }
}
