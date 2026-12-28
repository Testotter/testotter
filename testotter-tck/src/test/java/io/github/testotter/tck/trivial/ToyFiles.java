package io.github.testotter.tck.trivial;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.SourceRange;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.TestDiscovery;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** The line format of {@code tests.toy} files: {@code test <name> @<clause ID>}. */
final class ToyFiles {

  private ToyFiles() {}

  static TestDiscovery discoverTests(final ProjectLayout layout) {
    final List<DiscoveredTest> tests = new ArrayList<>();
    layout.managedTestSources().forEach(root -> discover(root.resolve("tests.toy"), true, tests));
    layout
        .handWrittenTestSources()
        .forEach(root -> discover(root.resolve("tests.toy"), false, tests));
    return new TestDiscovery(tests, List.of());
  }

  static String renameClause(final DiscoveredTest test, final ClauseId newId) {
    final List<String> lines = new ArrayList<>(lines(test.file()));
    final int index = test.range().startLine() - 1;
    lines.set(
        index,
        lines.get(index).replace("@" + test.clause().orElseThrow().value(), "@" + newId.value()));
    return String.join("\n", lines) + "\n";
  }

  static void discover(final Path file, final boolean managed, final List<DiscoveredTest> tests) {
    final List<String> lines = lines(file);
    for (int i = 0; i < lines.size(); i++) {
      final String line = normalized(lines.get(i));
      if (line.startsWith("test ")) {
        tests.add(
            new DiscoveredTest(
                file.getParent().getFileName() + "#" + line.split(" ", -1)[1],
                file,
                new SourceRange(i + 1, i + 1),
                managed,
                clause(line),
                Optional.empty(),
                Optional.empty(),
                Optional.empty()));
      }
    }
  }

  private static Optional<ClauseId> clause(final String line) {
    return Arrays.stream(line.split(" ", -1))
        .filter(token -> token.startsWith("@"))
        .map(token -> new ClauseId(token.substring(1)))
        .findFirst();
  }

  /** Drops comments and collapses whitespace. */
  static String normalized(final String line) {
    final int comment = line.indexOf('#');
    return (comment < 0 ? line : line.substring(0, comment)).strip().replaceAll("\\s+", " ");
  }

  static List<String> lines(final Path file) {
    try {
      return Files.readAllLines(file, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
