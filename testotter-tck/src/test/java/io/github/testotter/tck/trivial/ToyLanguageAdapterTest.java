package io.github.testotter.tck.trivial;

import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.tck.LanguageAdapterContract;
import io.github.testotter.tck.SourceEdit;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** A toy language adapter passes {@link LanguageAdapterContract}. */
class ToyLanguageAdapterTest extends LanguageAdapterContract {

  static final String FILE = "tests/tests.toy";

  @Override
  protected LanguageAdapter extension() {
    return new ToyLanguageAdapter();
  }

  /** A fixture project with one managed file: a fixture line and two tests. */
  static ProjectLayout toyProject(final Path dir) throws IOException {
    final Path tests = Files.createDirectories(dir.resolve("tests"));
    Files.writeString(
        tests.resolve("tests.toy"),
        "setup ledger 0 # shared\ntest refund   expect 1 @TOY-001\ntest partial expect 2\n",
        StandardCharsets.UTF_8);
    final Path hand = Files.createDirectories(dir.resolve("hand"));
    Files.writeString(hand.resolve("tests.toy"), "test legacy expect 0\n", StandardCharsets.UTF_8);
    return new ProjectLayout(
        dir, List.of(), List.of(), List.of(tests), List.of(hand), List.of(), List.of());
  }

  @Override
  protected ProjectLayout fixtureProject(final Path dir) throws IOException {
    return toyProject(dir);
  }

  @Override
  protected List<String> fixtureTestIds() {
    return List.of("tests#refund", "tests#partial", "hand#legacy");
  }

  @Override
  protected List<SourceEdit> formattingEdits() {
    return List.of(
        SourceEdit.of(FILE, "refund   expect", "refund expect"),
        SourceEdit.of(FILE, "# shared", "# shared by every test"));
  }

  @Override
  protected List<SourceEdit> testEdits() {
    return List.of(
        new SourceEdit(FILE, "expect 2", "expect 3", "tests#partial"),
        new SourceEdit("hand/tests.toy", "expect 0", "expect 1", "hand#legacy"));
  }

  @Override
  protected List<SourceEdit> fixtureEdits() {
    return List.of(SourceEdit.of(FILE, "ledger 0", "ledger 5"));
  }
}
