package io.github.testotter.lang.java.guardrail;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ParserConfiguration.LanguageLevel;
import com.github.javaparser.Problem;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.PackageDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.type.TypeParameter;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A parsed generated file with name resolution from its imports only (LLD §10.4): no class path, so
 * results depend on the source text alone.
 */
final class JavaFile {

  private final CompilationUnit unit;
  private final String packageName;
  private final Set<String> declaredTypes;
  private final Set<String> variables;
  private final Set<String> methods;

  private JavaFile(final CompilationUnit unit) {
    this.unit = unit;
    this.packageName =
        unit.getPackageDeclaration().map(PackageDeclaration::getNameAsString).orElse("");
    final Set<String> types = new LinkedHashSet<>();
    unit.findAll(TypeDeclaration.class).forEach(type -> types.add(type.getNameAsString()));
    unit.findAll(TypeParameter.class).forEach(type -> types.add(type.getNameAsString()));
    this.declaredTypes = Set.copyOf(types);
    final Set<String> names = new LinkedHashSet<>();
    unit.findAll(VariableDeclarator.class).forEach(v -> names.add(v.getNameAsString()));
    unit.findAll(Parameter.class).forEach(p -> names.add(p.getNameAsString()));
    this.variables = Set.copyOf(names);
    this.methods =
        unit.findAll(MethodDeclaration.class).stream()
            .map(MethodDeclaration::getNameAsString)
            .collect(Collectors.toUnmodifiableSet());
  }

  /**
   * The outcome of parsing a source text.
   *
   * @param file the parsed file, if the source parses
   * @param problem the first parse problem otherwise
   * @param line the line of the problem, if known
   */
  record Parsed(Optional<JavaFile> file, String problem, Optional<Integer> line) {}

  /** Parses a source text with JavaParser at language level 21. */
  static Parsed parse(final String source) {
    final ParseResult<CompilationUnit> result =
        new JavaParser(new ParserConfiguration().setLanguageLevel(LanguageLevel.JAVA_21))
            .parse(source);
    if (result.isSuccessful()) {
      return new Parsed(result.getResult().map(JavaFile::new), "", Optional.empty());
    }
    final Problem problem = result.getProblems().get(0);
    final Optional<Integer> line =
        problem.getLocation().flatMap(l -> l.getBegin().getRange()).map(r -> r.begin.line);
    return new Parsed(Optional.empty(), problem.getMessage(), line);
  }

  CompilationUnit unit() {
    return unit;
  }

  String packageName() {
    return packageName;
  }

  List<ImportDeclaration> imports() {
    return unit.getImports();
  }

  /** Whether a name is declared as a type or type parameter in this file. */
  boolean declaresType(final String simpleName) {
    return declaredTypes.contains(simpleName);
  }

  /** Whether a name is declared as a field, local variable or parameter in this file. */
  boolean declaresVariable(final String name) {
    return variables.contains(name);
  }

  /** The fully qualified name of a type declared in this package. */
  String inPackage(final String name) {
    return packageName.isEmpty() ? name : packageName + "." + name;
  }

  /**
   * Returns the fully qualified names a simple type name can stand for. A single-type import or a
   * type of this file names it exactly; a {@code java.lang} type stands for itself; otherwise it is
   * in this package or in a package imported on demand.
   */
  Set<String> typeCandidates(final String simpleName) {
    if (declaresType(simpleName)) {
      return Set.of(inPackage(simpleName));
    }
    for (final ImportDeclaration imp : imports()) {
      if (!imp.isStatic()
          && !imp.isAsterisk()
          && imp.getName().getIdentifier().equals(simpleName)) {
        return Set.of(imp.getNameAsString());
      }
    }
    if (JavaLang.TYPES.contains(simpleName)) {
      return Set.of("java.lang." + simpleName);
    }
    final Set<String> candidates = new LinkedHashSet<>();
    candidates.add(inPackage(simpleName));
    for (final ImportDeclaration imp : imports()) {
      if (!imp.isStatic() && imp.isAsterisk()) {
        candidates.add(imp.getNameAsString() + "." + simpleName);
      }
    }
    return Collections.unmodifiableSet(candidates);
  }

  /**
   * Returns the possible owners of a method call: the type its scope names, or for an unqualified
   * call the types it is statically imported from. An instance call on a variable or expression has
   * no known owner.
   */
  Set<String> owners(final MethodCallExpr call) {
    final Optional<Expression> scope = call.getScope();
    if (scope.isPresent()) {
      return Ast.nameChain(scope.get()).map(this::chainOwners).orElse(Set.of());
    }
    final String name = call.getNameAsString();
    if (methods.contains(name)) {
      return Set.of();
    }
    final Set<String> single = new LinkedHashSet<>();
    final Set<String> onDemand = new LinkedHashSet<>();
    for (final ImportDeclaration imp : imports()) {
      if (imp.isStatic() && imp.isAsterisk()) {
        onDemand.add(imp.getNameAsString());
      } else if (imp.isStatic() && imp.getName().getIdentifier().equals(name)) {
        imp.getName().getQualifier().ifPresent(owner -> single.add(owner.asString()));
      }
    }
    return Collections.unmodifiableSet(single.isEmpty() ? onDemand : single);
  }

  /**
   * Resolves a dotted name chain used as a type: an upper-case first name is a type, resolved
   * through the imports; a lower-case first name that is not a variable starts a fully qualified
   * name if a later name is upper case.
   */
  Set<String> chainOwners(final List<String> chain) {
    final String first = chain.get(0);
    if (declaresVariable(first)) {
      return Set.of();
    }
    final String rest =
        chain.size() > 1 ? "." + String.join(".", chain.subList(1, chain.size())) : "";
    if (Ast.isUpper(first)) {
      return typeCandidates(first).stream()
          .map(owner -> owner + rest)
          .collect(
              Collectors.collectingAndThen(
                  Collectors.toCollection(LinkedHashSet::new), Collections::unmodifiableSet));
    }
    return chain.stream().anyMatch(Ast::isUpper) ? Set.of(String.join(".", chain)) : Set.of();
  }
}
