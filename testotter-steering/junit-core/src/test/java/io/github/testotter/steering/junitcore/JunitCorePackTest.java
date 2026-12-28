package io.github.testotter.steering.junitcore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.testotter.core.spec.FrontMatterParser;
import io.github.testotter.core.spec.SpecFile;
import io.github.testotter.core.spec.SpecParser;
import io.github.testotter.core.steering.EffectiveSteering;
import io.github.testotter.core.steering.JarSteeringSource;
import io.github.testotter.core.steering.LoadedSteering;
import io.github.testotter.core.steering.RuleSet;
import io.github.testotter.core.steering.SteeringResolver;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.guardrail.SteeringLint;
import io.github.testotter.spi.steering.SteeringSourceContext;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Loads the {@code junit-core} pack from its built JAR through the steering resolver (LLD §7.2,
 * §7.3, §23.5).
 */
class JunitCorePackTest {

  private static final String PACK_ID = "junit-core";

  /**
   * The lint checks of the pack, each with a name its pattern must match and a nearby name it must
   * not match (pattern semantics: LLD §7.1).
   */
  private static final List<PackLint> LINTS =
      List.of(
          new PackLint(
              "junit-core.no-junit4-test",
              "forbidImport",
              "org.junit.Test",
              "org.junit.Test",
              "org.junit.jupiter.api.Test"),
          new PackLint(
              "junit-core.no-junit4-assert",
              "forbidImport",
              "org.junit.Assert*",
              "org.junit.Assert.assertEquals",
              "org.junit.jupiter.api.Assertions"),
          new PackLint(
              "junit-core.no-junit4-runner",
              "forbidImport",
              "org.junit.runner.*",
              "org.junit.runner.RunWith",
              "org.junit.platform.suite.api.Suite"),
          new PackLint(
              "junit-core.no-junit3",
              "forbidImport",
              "junit.framework.*",
              "junit.framework.TestCase",
              "org.junit.jupiter.api.TestInfo"),
          new PackLint(
              "junit-core.no-test-order",
              "forbidAnnotation",
              "org.junit.jupiter.api.Order",
              "org.junit.jupiter.api.Order",
              "org.junit.jupiter.api.OrderTest"),
          new PackLint(
              "junit-core.no-method-order",
              "forbidAnnotation",
              "org.junit.jupiter.api.TestMethodOrder",
              "org.junit.jupiter.api.TestMethodOrder",
              "org.junit.jupiter.api.TestClassOrder"));

  @Test
  void jarHoldsOnlyThePackFile() {
    assertThat(load().ruleSets())
        .extracting(RuleSet::id, RuleSet::origin, RuleSet::optional)
        .containsExactly(
            tuple(PACK_ID, jar().getFileName() + "!/testotter-steering/" + PACK_ID + ".md", false));
  }

  @Test
  void unitSpecGetsThePack() {
    assertResolvedPack(resolve("level: unit\nsubject: com.acme.Refunds\n"));
  }

  @Test
  void integrationSpecGetsThePack() {
    assertResolvedPack(resolve("level: integration\ndriver: payments-api\n"));
  }

  @Test
  void lintPatternsMatchTheIntendedNames() {
    for (final PackLint lint : LINTS) {
      assertThat(matches(lint.argument(), lint.matching())).as(lint.ruleId()).isTrue();
      assertThat(matches(lint.argument(), lint.notMatching())).as(lint.ruleId()).isFalse();
    }
  }

  private static void assertResolvedPack(final EffectiveSteering steering) {
    assertThat(steering.sets()).extracting(RuleSet::id).containsExactly(PACK_ID);
    assertThat(steering.renderedMarkdown()).isEqualTo(golden());
    assertThat(steering.lints())
        .containsExactlyElementsOf(
            LINTS.stream()
                .map(lint -> new SteeringLint(lint.ruleId(), lint.check(), lint.argument()))
                .toList());
  }

  private static Path jar() {
    return Path.of(System.getProperty("testotter.steering.packJar"));
  }

  private static LoadedSteering load() {
    return LoadedSteering.load(
        List.of(new JarSteeringSource(List.of(jar()), 0)),
        new SteeringSourceContext(Path.of("").toAbsolutePath()));
  }

  private static EffectiveSteering resolve(final String levelLines) {
    final String text =
        "---\ntestotter: 1\n" + levelLines + "---\n## PACK-001 Pack\nThen it works\n";
    final Spec spec =
        SpecParser.parse(
                new SpecFile(
                    "specs/pack.md",
                    Path.of("specs/pack.md"),
                    text,
                    FrontMatterParser.parse(text).orElseThrow()))
            .spec()
            .orElseThrow();
    return SteeringResolver.resolve(load(), spec, spec.clauses().get(0));
  }

  private static String golden() {
    try (InputStream in =
        JunitCorePackTest.class.getResourceAsStream("/golden/" + PACK_ID + ".md")) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  /** {@code *} matches any characters, dots included; everything else matches exactly. */
  private static boolean matches(final String pattern, final String name) {
    final String regex =
        Arrays.stream(pattern.split("\\*", -1))
            .map(Pattern::quote)
            .collect(Collectors.joining(".*"));
    return Pattern.matches(regex, name);
  }

  /** A lint check of the pack with one name it matches and one it does not. */
  private record PackLint(
      String ruleId, String check, String argument, String matching, String notMatching) {}
}
