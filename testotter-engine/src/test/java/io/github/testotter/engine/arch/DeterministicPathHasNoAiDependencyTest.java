package io.github.testotter.engine.arch;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

/**
 * HLD D4, LLD §3.1 and §25.3: the deterministic path (core, engine, language adapters) never
 * depends on generation, agent adapters, the AWS credential provider, an HTTP client or an AI SDK,
 * so the build can never call an LLM.
 */
class DeterministicPathHasNoAiDependencyTest {

  private static final ArchRule DETERMINISTIC_PATH_HAS_NO_AI_DEPENDENCY =
      noClasses()
          .that()
          .resideInAnyPackage(
              "io.github.testotter.core..",
              "io.github.testotter.engine..",
              "io.github.testotter.lang..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "io.github.testotter.generate..",
              "io.github.testotter.agent..",
              "io.github.testotter.credentials.aws..",
              "java.net.http..",
              "software.amazon.awssdk..",
              "com.anthropic..")
          .because(
              "the build never calls an LLM (HLD D4); generation is reached only through"
                  + " GenerationService on an isolated class path (LLD §25.3)")
          // The modules have no production classes before T0.4; the rule must not fail on that.
          .allowEmptyShould(true);

  @Test
  void deterministicPathHasNoAiDependency() {
    DETERMINISTIC_PATH_HAS_NO_AI_DEPENDENCY.check(
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("io.github.testotter"));
  }

  @Test
  void ruleDetectsNetworkDependencyInCore() {
    assertThat(
            DETERMINISTIC_PATH_HAS_NO_AI_DEPENDENCY
                .evaluate(
                    new ClassFileImporter().importPackages("io.github.testotter.core.archfixture"))
                .hasViolation())
        .isTrue();
  }
}
