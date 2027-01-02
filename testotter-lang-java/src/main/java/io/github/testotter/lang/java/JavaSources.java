package io.github.testotter.lang.java;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ParserConfiguration.LanguageLevel;
import com.github.javaparser.Problem;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Finds and parses types in Java source roots (JavaParser, language level 21). */
final class JavaSources {

  private JavaSources() {}

  /**
   * A type found in a source file.
   *
   * @param file the source file
   * @param text the file content, with {@code \n} line breaks
   * @param unit the parsed file
   * @param type the type
   */
  record Located(Path file, String text, CompilationUnit unit, TypeDeclaration<?> type) {}

  /** Finds a type by fully qualified name; nested types use {@code .} ({@code a.Outer.Inner}). */
  static Optional<Located> find(final List<Path> roots, final String fqcn) {
    final List<String> parts = Arrays.asList(fqcn.split("\\.", -1));
    for (final Path root : roots) {
      for (int split = parts.size() - 1; split >= 0; split--) {
        final Path file = root.resolve(String.join("/", parts.subList(0, split + 1)) + ".java");
        if (Files.isRegularFile(file)) {
          final Optional<Located> found = locate(file, parts.subList(split, parts.size()));
          if (found.isPresent()) {
            return found;
          }
        }
      }
    }
    return Optional.empty();
  }

  private static Optional<Located> locate(final Path file, final List<String> names) {
    final String text = read(file);
    final CompilationUnit unit = parse(file, text);
    Optional<TypeDeclaration<?>> type =
        unit.getTypes().stream().filter(t -> t.getNameAsString().equals(names.get(0))).findFirst();
    for (final String name : names.subList(1, names.size())) {
      type = type.flatMap(outer -> nested(outer, name));
    }
    return type.map(t -> new Located(file, text, unit, t));
  }

  private static Optional<TypeDeclaration<?>> nested(
      final TypeDeclaration<?> outer, final String name) {
    return outer.getMembers().stream()
        .filter(BodyDeclaration::isTypeDeclaration)
        .<TypeDeclaration<?>>map(BodyDeclaration::asTypeDeclaration)
        .filter(t -> t.getNameAsString().equals(name))
        .findFirst();
  }

  static String read(final Path file) {
    try {
      return new String(Files.readAllBytes(file), StandardCharsets.UTF_8).replace("\r\n", "\n");
    } catch (IOException e) {
      throw JavaErrors.unparseableSource(slashes(file), e.getMessage(), e);
    }
  }

  static CompilationUnit parse(final Path file, final String text) {
    final ParseResult<CompilationUnit> result =
        new JavaParser(new ParserConfiguration().setLanguageLevel(LanguageLevel.JAVA_21))
            .parse(text);
    if (!result.isSuccessful()) {
      throw JavaErrors.unparseableSource(
          slashes(file),
          result.getProblems().stream()
              .map(Problem::getVerboseMessage)
              .collect(Collectors.joining("; ")),
          null);
    }
    return result.getResult().orElseThrow();
  }

  static String slashes(final Path path) {
    return path.toString().replace('\\', '/');
  }

  /** Lists the {@code .java} files below a root, sorted by relative path; none if it is absent. */
  static List<Path> javaFiles(final Path root) {
    if (!Files.isDirectory(root)) {
      return List.of();
    }
    try (Stream<Path> files = Files.walk(root)) {
      return files
          .filter(file -> Files.isRegularFile(file) && file.toString().endsWith(".java"))
          .sorted(Comparator.comparing(file -> slashes(root.relativize(file))))
          .toList();
    } catch (IOException e) {
      throw JavaErrors.unparseableSource(slashes(root), e.getMessage(), e);
    } catch (UncheckedIOException e) {
      // Files.walk reports errors below the root while the stream is consumed.
      throw JavaErrors.unparseableSource(slashes(root), e.getCause().getMessage(), e);
    }
  }
}
