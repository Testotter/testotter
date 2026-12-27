package io.github.testotter.engine;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.verify.ClauseVerdict;
import io.github.testotter.core.verify.JudgedClause;
import io.github.testotter.core.verify.JudgedTest;
import io.github.testotter.core.verify.Outcome;
import io.github.testotter.core.verify.TestVerdict;
import io.github.testotter.core.verify.VerifyState;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link TestotterEngine#verify} on the {@code refunds} fixture project. */
class VerifyOperationTest {

  private static final String TEST = "src/testotterTest/java/com/acme/RefundSpecTest.java";
  private static final String HAND_WRITTEN = "src/test/java/com/acme/NewRefundTest.java";

  @TempDir Path tempDir;

  @Test
  void reproducesThePipelineGolden() throws IOException {
    final VerifyResult result = new EngineFixture(tempDir).engine().verify(new VerifyOptions());

    assertThat(render(result))
        .isEqualTo(
            Files.readString(
                TestResources.pipelineFixtures().resolve("golden/pipeline/refunds.txt"),
                StandardCharsets.UTF_8));
    assertThat(result.failed()).isFalse();
  }

  @Test
  void writesVerifyJson() {
    final EngineFixture fixture = new EngineFixture(tempDir);

    final VerifyResult result = fixture.engine().verify(new VerifyOptions());

    assertThat(result.json())
        .isEqualTo(TestResources.resource("golden/engine/refunds-verify.json"));
    assertThat(fixture.read("build/testotter/verify/verify.json")).isEqualTo(result.json());
  }

  @Test
  void anEditedManagedTestFails() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.replace(TEST, "Orders.amount(\"10.00\"), 10)", "Orders.amount(\"10.00\"), 9)");

    final VerifyResult result = fixture.engine().verify(new VerifyOptions());

    assertThat(result.failed()).isTrue();
    assertThat(result.report().clauses())
        .extracting(JudgedClause::verdict)
        .extracting(ClauseVerdict::state)
        .containsExactly(VerifyState.TEST_EDITED, VerifyState.IN_SYNC);
  }

  @Test
  void aSpecThatCannotBeParsedFails() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.write("specs/broken.md", "---\ntestotter: [\n---\n# Broken\n");

    final VerifyResult result = fixture.engine().verify(new VerifyOptions());

    assertThat(result.invalidSpecs()).containsExactly("specs/broken.md");
    assertThat(result.report().failed()).isFalse();
    assertThat(result.failed()).isTrue();
  }

  @Test
  void changedInputsWarnUnlessConfiguredToFail() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.replace("testotter/steering/assertj.md", "for all assertions", "for every assertion");

    final VerifyResult warn = fixture.engine().verify(new VerifyOptions());
    final VerifyResult fail =
        fixture
            .engine("testotter: 1\nverify: { inputsChanged: fail }\n")
            .verify(new VerifyOptions());

    assertThat(warn.report().clauses())
        .allSatisfy(clause -> {
          assertThat(clause.verdict().state()).isEqualTo(VerifyState.INPUTS_CHANGED);
          assertThat(clause.outcome()).isEqualTo(Outcome.WARN);
        });
    assertThat(warn.failed()).isFalse();
    assertThat(fail.failed()).isTrue();
  }

  @Test
  void aSteeringPackChangesTheInputs() throws IOException {
    final EngineFixture fixture = new EngineFixture(tempDir);
    final Path jar = fixture.dir.resolve("packs/house.jar");
    Files.createDirectories(jar.getParent());
    try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(jar))) {
      out.putNextEntry(new ZipEntry("testotter-steering/house.md"));
      out.write(
          "---\nid: house\ntitle: House rules\n---\nName tests after the clause.\n"
              .getBytes(StandardCharsets.UTF_8));
      out.closeEntry();
    }

    final VerifyResult result =
        fixture
            .engine("testotter: 1\nsteering: { packs: [packs/house.jar] }\n")
            .verify(new VerifyOptions());

    assertThat(result.report().clauses())
        .extracting(JudgedClause::verdict)
        .extracting(ClauseVerdict::state)
        .containsOnly(VerifyState.INPUTS_CHANGED);
  }

  @Test
  void newOrphansFailUnlessConfiguredToWarn() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.write(
        HAND_WRITTEN,
        """
        package com.acme;

        import org.junit.jupiter.api.Test;

        class NewRefundTest {
          @Test
          void works() {}
        }
        """);

    final VerifyResult fail = fixture.engine().verify(new VerifyOptions());
    final VerifyResult warn =
        fixture
            .engine("testotter: 1\nverify: { orphans: { failOnNew: false } }\n")
            .verify(new VerifyOptions());

    assertThat(fail.report().tests())
        .extracting(JudgedTest::verdict)
        .extracting(TestVerdict::state)
        .contains(VerifyState.ORPHAN_NEW);
    assertThat(fail.failed()).isTrue();
    assertThat(warn.failed()).isFalse();
  }

  /** The verdicts in the format of the pipeline golden file. */
  static String render(final VerifyResult result) {
    final StringBuilder out = new StringBuilder(256);
    for (final JudgedClause judged : result.report().clauses()) {
      final ClauseVerdict verdict = judged.verdict();
      out.append("clause ")
          .append(verdict.spec())
          .append(' ')
          .append(verdict.clause())
          .append(' ')
          .append(verdict.state())
          .append(' ')
          .append(verdict.tests())
          .append('\n');
    }
    for (final JudgedTest judged : result.report().tests()) {
      out.append("test ")
          .append(judged.verdict().test())
          .append(' ')
          .append(judged.verdict().state())
          .append('\n');
    }
    result
        .report()
        .baselineCanShrink()
        .forEach(id -> out.append("baseline-can-shrink ").append(id).append('\n'));
    return out.toString();
  }
}
