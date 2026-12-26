package io.github.testotter.core.pipeline;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.lock.LockStore;
import io.github.testotter.core.verify.VerifyState;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The deterministic pipeline on the {@code refunds} fixture project (plan T4.4, LLD §20): the
 * unchanged project gives the golden result, and each edit flips exactly the expected states.
 */
class PipelineIntegrationTest {

  private static final String SPEC = "specs/refund.md";

  @TempDir private Path dir;

  private static String golden() throws IOException {
    try (InputStream in =
        PipelineIntegrationTest.class.getResourceAsStream("/golden/pipeline/refunds.txt")) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private Pipeline.Run run() throws IOException {
    return new Pipeline(dir).run();
  }

  @Test
  void unchangedProjectMatchesTheGoldenResult() throws IOException {
    FixtureProject.copy("refunds", dir);

    final Pipeline.Run run = run();

    assertThat(run.findings()).isEmpty();
    assertThat(run.discovery().problems()).isEmpty();
    assertThat(ResultText.render(run.result())).isEqualTo(golden());
  }

  @Test
  void theFixtureLockMatchesTheCurrentHashes() throws IOException {
    FixtureProject.copy("refunds", dir);

    final LockFile locked = new LockStore(dir).read(SPEC).orElseThrow();

    assertThat(run().currentLocks().get(SPEC))
        .as("regenerate the fixture lock if this fails after an intended fixture change")
        .isEqualTo(locked);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("io.github.testotter.core.pipeline.PipelineEdits#edits")
  void anEditFlipsExactlyTheExpectedStates(
      final String name, final PipelineEdits.Edit edit, final Map<String, VerifyState> changes)
      throws IOException {
    FixtureProject.copy("refunds", dir);
    final Map<String, VerifyState> expected = ResultText.states(run().result());
    expected.putAll(changes);

    edit.apply(dir);

    assertThat(ResultText.states(run().result())).as(name).isEqualTo(expected);
  }
}
