package io.github.testotter.core.coverage;

import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.lock.Provenance;
import io.github.testotter.core.spec.FrontMatterParser;
import io.github.testotter.core.spec.SpecFile;
import io.github.testotter.core.spec.SpecParser;
import io.github.testotter.core.verify.ClauseVerdict;
import io.github.testotter.core.verify.VerifyResult;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.TestStatus;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The Cobertura fixture: {@code REFUND-001} is L2 and asserts its {@code Then} step (index 4) but
 * not the {@code And} after it; {@code REFUND-002} is L1 (edited, failing); {@code CHARGE-001} is
 * L0 without a lock.
 */
final class CoberturaFixture {

  static final String REFUND = "specs/payment/refund.md";
  static final String CHARGE = "specs/disputes/chargeback.md";
  static final String CLASS = "com.acme.payment.RefundServiceSpecTest";
  static final Instant TIMESTAMP = Instant.parse("2026-12-26T10:15:30Z");

  private CoberturaFixture() {}

  static String resource(final String name) {
    try (InputStream in =
        Objects.requireNonNull(
            CoberturaFixture.class.getResourceAsStream("/cobertura/" + name), name)) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static Spec spec(final String root, final String path) {
    final String text = resource(root + path);
    return SpecParser.parse(
            new SpecFile(path, Path.of(path), text, FrontMatterParser.parse(text).orElseThrow()))
        .spec()
        .orElseThrow();
  }

  static List<Spec> specs(final String root) {
    return List.of(spec(root, REFUND), spec(root, CHARGE));
  }

  static VerifyResult verify() {
    return new VerifyResult(
        List.of(
            verdict(REFUND, "REFUND-001", VerifyState.IN_SYNC, List.of(CLASS + "#full")),
            verdict(REFUND, "REFUND-002", VerifyState.TEST_EDITED, List.of(CLASS + "#late")),
            verdict(CHARGE, "CHARGE-001", VerifyState.MISSING_TEST, List.of())),
        List.of(),
        List.of());
  }

  private static ClauseVerdict verdict(
      final String spec, final String id, final VerifyState state, final List<String> tests) {
    return new ClauseVerdict(spec, new ClauseId(id), state, tests, Optional.empty());
  }

  static CoverageReport report(final List<Spec> specs) {
    return report(specs, Set.of());
  }

  static CoverageReport report(final List<Spec> specs, final Set<String> strongTests) {
    return CoverageEngine.compute(
        specs,
        verify(),
        new TestResults(
            Map.of(CLASS + "#full", TestStatus.PASSED, CLASS + "#late", TestStatus.FAILED),
            List.of()),
        strongTests);
  }

  /** Index 1 is a {@code Given}; 99 and -1 are out of range: all three are ignored. */
  static Map<String, LockFile> locks() {
    return Map.of(
        REFUND,
        LockFile.of(
            REFUND,
            CLASS,
            "sha256:fixture",
            Map.of(
                new ClauseId("REFUND-001"), entry(CLASS + "#full", List.of(4, 1, 99, -1)),
                new ClauseId("REFUND-002"), entry(CLASS + "#late", List.of(2)))));
  }

  private static LockEntry entry(final String test, final List<Integer> asserted) {
    return new LockEntry(
        "sha256:clause",
        "sha256:inputs",
        test,
        "sha256:test",
        asserted,
        List.of(),
        new Provenance(
            "scripted", "m", "junit-unit@1", "s", "s", "s", false, Instant.EPOCH, "0.1.0"),
        Optional.empty());
  }

  static String xml(final String root) {
    final List<Spec> specs = specs(root);
    return CoberturaWriter.toXml(report(specs), specs, locks(), "/work/project", TIMESTAMP);
  }
}
