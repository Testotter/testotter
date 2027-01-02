package io.github.testotter.lang.java;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import io.github.testotter.model.ClauseId;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The text and syntax tree of a test class, for merging by splicing text (LLD §10.6). Line breaks
 * are {@code \n}.
 *
 * @param text the source
 * @param unit its syntax tree
 * @param offsets the offsets of its nodes
 */
record ClassText(String text, CompilationUnit unit, Offsets offsets) {

  /**
   * Parses a class.
   *
   * @throws io.github.testotter.model.TestotterException {@code TOE-302} if it does not parse or
   *     declares no type
   */
  static ClassText parse(final Path file, final String source) {
    final String text = source.replace("\r\n", "\n").replace('\r', '\n');
    final CompilationUnit unit = JavaSources.parse(file, text);
    if (unit.getTypes().isEmpty()) {
      throw JavaErrors.unparseableSource(
          JavaSources.slashes(file), "the file declares no type", null);
    }
    return new ClassText(text, unit, Offsets.of(text));
  }

  /** The first top-level type, the managed class. */
  TypeDeclaration<?> type() {
    return unit.getType(0);
  }

  /** The fully qualified name of {@link #type()}. */
  String className() {
    return unit.getPackageDeclaration()
        .map(p -> p.getNameAsString() + "." + type().getNameAsString())
        .orElse(type().getNameAsString());
  }

  /** The methods of {@link #type()} with a valid {@code @TestotterClause}, in source order. */
  Map<ClauseId, MethodDeclaration> clauseMethods() {
    final Map<ClauseId, MethodDeclaration> methods = new LinkedHashMap<>();
    for (final MethodDeclaration method : type().getMethods()) {
      Annotations.find(method, "TestotterClause")
          .flatMap(annotation -> Annotations.text(annotation, "value"))
          .filter(ClauseId::isValid)
          .ifPresent(id -> methods.putIfAbsent(new ClauseId(id), method));
    }
    return methods;
  }

  /** The text of a node with its comment. */
  String of(final Node node) {
    final Offsets.Span span = offsets.span(node);
    return text.substring(span.start(), span.end());
  }

  /** The offset of the closing brace of {@link #type()}. */
  int bodyEnd() {
    return offsets.end(type()) - 1;
  }

  /** The text of every import declaration. */
  List<String> imports() {
    return unit.getImports().stream().map(this::of).toList();
  }

  /** Where the imports are, or where they go: after the package declaration. */
  Offsets.Span importSpan() {
    final List<ImportDeclaration> imports = unit.getImports();
    if (imports.isEmpty()) {
      final int at = unit.getPackageDeclaration().map(offsets::end).orElse(0);
      return new Offsets.Span(at, at);
    }
    return new Offsets.Span(
        offsets.start(imports.get(0)), offsets.end(imports.get(imports.size() - 1)));
  }
}
