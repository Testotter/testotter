package io.github.testotter.core.coverage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import io.github.testotter.spi.lang.TestStatus;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TestResultReaderTest {

  @TempDir Path dir;

  @Test
  void aMissingDirectoryIsListedAndYieldsNoResults() {
    final Path missing = dir.resolve("testotterTest");

    final TestResults results = TestResultReader.read(List.of(missing));

    assertThat(results.statuses()).isEmpty();
    assertThat(results.missingDirectories()).containsExactly(missing);
  }

  @Test
  void resultsOfSeveralDirectoriesAggregate() throws IOException {
    new Otr().started(1, "A", "flaky").finished(1, "SUCCESSFUL").write(dir, "unit/1/r.xml");
    new Otr().started(1, "A", "flaky").finished(1, "FAILED").write(dir, "pending/1/r.xml");
    new Otr().started(1, "A", "partly").finished(1, "SUCCESSFUL").write(dir, "unit/2/r.xml");
    new Otr().started(1, "A", "partly").finished(1, "ABORTED").write(dir, "pending/2/r.xml");
    new Otr().started(1, "A", "steady").finished(1, "SUCCESSFUL").write(dir, "unit/3/r.xml");
    new Otr().started(1, "A", "steady").finished(1, "SUCCESSFUL").write(dir, "pending/3/r.xml");

    final TestResults results =
        TestResultReader.read(List.of(dir.resolve("unit"), dir.resolve("pending")));

    assertThat(results.statuses())
        .containsExactly(
            entry("A#flaky", TestStatus.FAILED),
            entry("A#partly", TestStatus.SKIPPED),
            entry("A#steady", TestStatus.PASSED));
  }

  @Test
  void aFailureIsKeptWhateverTheOrder() throws IOException {
    new Otr()
        .started(1, "A", "m")
        .finished(1, "FAILED")
        .started(2, "A", "m")
        .finished(2, "SKIPPED")
        .started(3, "A", "m")
        .finished(3, "SUCCESSFUL")
        .write(dir, "r.xml");

    assertThat(TestResultReader.read(List.of(dir)).status("A#m")).contains(TestStatus.FAILED);
  }

  @Test
  void anErroredTestFails() throws IOException {
    new Otr().started(1, "A", "m").finished(1, "ERRORED").write(dir, "r.xml");

    assertThat(TestResultReader.read(List.of(dir)).status("A#m")).contains(TestStatus.FAILED);
  }

  @Test
  void aTestThatDidNotFinishFails() throws IOException {
    new Otr().started(1, "A", "m").write(dir, "r.xml");

    assertThat(TestResultReader.read(List.of(dir)).status("A#m")).contains(TestStatus.FAILED);
  }

  @Test
  void nodesWithoutAMethodSourceAreIgnored() throws IOException {
    new Otr()
        .raw("<e:started id=\"1\" name=\"engine\"/>")
        .raw("<e:finished id=\"1\"><result status=\"FAILED\"/></e:finished>")
        .raw("<sources><java:methodSource className=\"A\" methodName=\"outside\"/></sources>")
        .raw("<result status=\"FAILED\"/>")
        .write(dir, "r.xml");

    assertThat(TestResultReader.read(List.of(dir)).statuses()).isEmpty();
  }

  @Test
  void filesThatAreNotXmlAreIgnored() throws IOException {
    Files.writeString(dir.resolve("notes.txt"), "not a report");
    Files.createDirectories(dir.resolve("folder.xml"));

    assertThat(TestResultReader.read(List.of(dir)).statuses()).isEmpty();
  }

  @Test
  void theResultsAreUnmodifiableAndSortedByTestId() {
    final Map<String, TestStatus> source = new HashMap<>();
    source.put("B#m", TestStatus.PASSED);
    source.put("A#m", TestStatus.FAILED);

    final TestResults results = new TestResults(source, List.of());
    source.clear();

    assertThat(results.statuses())
        .containsExactly(entry("A#m", TestStatus.FAILED), entry("B#m", TestStatus.PASSED));
    assertThat(results.statuses()).isUnmodifiable();
  }
}
