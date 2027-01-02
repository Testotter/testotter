package io.github.testotter.lang.java;

import com.github.javaparser.Position;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Rewrites the clause ID of a managed test for a clause rename (LLD §12.5): the value of
 * {@code @TestotterClause} and the ID prefix of {@code @DisplayName}. The edits replace the string
 * literals in the original text, so line endings, formatting and comments stay as they are.
 */
final class ClauseRenamer {

  private static final Pattern NEWLINE = Pattern.compile("\r\n|\r|\n");

  private ClauseRenamer() {}

  /** The new text of the test's file. */
  static String rename(final DiscoveredTest test, final ClauseId newId) {
    final String text = read(test);
    final CompilationUnit unit = JavaSources.parse(test.file(), text);
    final MethodDeclaration method = TestHasher.method(unit, test);
    final StringLiteralExpr clause =
        Annotations.find(method, "TestotterClause")
            .flatMap(annotation -> Annotations.literal(annotation, "value"))
            .orElseThrow(() ->
                JavaErrors.unparseableSource(
                    JavaSources.slashes(test.file()),
                    "test " + test.id() + " has no @TestotterClause with a string literal",
                    null));
    final String oldId = clause.getValue();
    final List<Edit> edits = new ArrayList<>();
    edits.add(Edit.of(text, clause, newId.value()));
    Annotations.find(method, "DisplayName")
        .flatMap(annotation -> Annotations.literal(annotation, "value"))
        .filter(name -> name.getValue().startsWith(oldId))
        .ifPresent(name ->
            edits.add(
                Edit.of(text, name, newId.value() + name.getValue().substring(oldId.length()))));
    final StringBuilder out = new StringBuilder(text);
    edits.stream()
        .sorted(Comparator.comparingInt(Edit::start).reversed())
        .forEach(edit -> out.replace(edit.start(), edit.end(), edit.literal()));
    return out.toString();
  }

  private static String read(final DiscoveredTest test) {
    try {
      return Files.readString(test.file(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw JavaErrors.unparseableSource(JavaSources.slashes(test.file()), e.getMessage(), e);
    }
  }

  /**
   * Replaces a string literal, quotes included.
   *
   * @param start the offset of the opening quote
   * @param end the offset after the closing quote
   * @param literal the new literal
   */
  private record Edit(int start, int end, String literal) {

    static Edit of(final String text, final StringLiteralExpr expr, final String value) {
      return new Edit(
          offset(text, expr.getBegin().orElseThrow()),
          offset(text, expr.getEnd().orElseThrow()) + 1,
          "\"" + value + "\"");
    }

    /** The offset of a parser position; lines end with {@code \n}, {@code \r\n} or {@code \r}. */
    private static int offset(final String text, final Position position) {
      final int lineStart =
          NEWLINE
              .matcher(text)
              .results()
              .limit(position.line - 1L)
              .map(MatchResult::end)
              .reduce((first, second) -> second)
              .orElse(0);
      return lineStart + position.column - 1;
    }
  }
}
