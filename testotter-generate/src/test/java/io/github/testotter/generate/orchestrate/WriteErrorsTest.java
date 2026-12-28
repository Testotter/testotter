package io.github.testotter.generate.orchestrate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.generate.prompt.RenderedPrompt;
import io.github.testotter.generate.write.GenerateReport;
import io.github.testotter.generate.write.ManagedFiles;
import io.github.testotter.generate.write.ReportWriter;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.agent.Usage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Files of a generation run that cannot be written fail with TOE-908 (LLD §17). */
class WriteErrorsTest {

  @TempDir Path dir;

  /** A regular file where a directory is needed. */
  private Path blocker() throws IOException {
    return Files.writeString(dir.resolve("blocker"), "x", StandardCharsets.UTF_8);
  }

  @Test
  void aManagedClassThatCannotBeWrittenFails() throws IOException {
    blocker();
    final MergedFile merged =
        new MergedFile(Path.of("blocker/A.java"), Optional.of("class A {}\n"), false, Map.of());

    assertThatThrownBy(() -> new ManagedFiles(dir).write(merged))
        .isInstanceOfSatisfying(TestotterException.class, e -> code(e))
        .hasMessageStartingWith("cannot write blocker/A.java: ");
  }

  @Test
  void aReportThatCannotBeWrittenFails() throws IOException {
    final Path output = blocker();
    final GenerateReport report = new GenerateReport(false, List.of(), Usage.ZERO, Timings.ZERO);

    assertThatThrownBy(() -> ReportWriter.writeMarkdown(output, report))
        .isInstanceOfSatisfying(TestotterException.class, e -> code(e));
  }

  @Test
  void aPromptThatCannotBeWrittenFails() throws IOException {
    final PromptDump dump = new PromptDump(true, blocker());
    final RenderedPrompt prompt = new RenderedPrompt("t@1", "s", "u", 0);

    assertThatThrownBy(() -> dump.prompt("specs/a.md", 1, prompt))
        .isInstanceOfSatisfying(TestotterException.class, e -> code(e));
  }

  private static void code(final TestotterException e) {
    assertThat(e.code()).isEqualTo("TOE-908");
  }
}
