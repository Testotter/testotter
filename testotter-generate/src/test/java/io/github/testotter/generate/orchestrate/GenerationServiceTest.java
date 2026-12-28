package io.github.testotter.generate.orchestrate;

import static io.github.testotter.generate.orchestrate.Answers.BOTH;
import static io.github.testotter.generate.orchestrate.Answers.GOOD;
import static io.github.testotter.generate.orchestrate.Answers.okAnswer;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.generate.DefaultGenerationService;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import io.github.testotter.spi.generate.GenerateResult;
import io.github.testotter.spi.generate.GenerationService;
import java.nio.file.Path;
import java.util.List;
import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The service front ends load from the generation class path (plan T9.8, LLD §23.9). */
class GenerationServiceTest {

  @TempDir Path dir;

  @Test
  void theServiceLoaderFindsTheDefaultService() {
    final List<GenerationService> services =
        ServiceLoader.load(GenerationService.class).stream()
            .map(ServiceLoader.Provider::get)
            .toList();

    assertThat(services).singleElement().isInstanceOf(DefaultGenerationService.class);
  }

  @Test
  void theServiceRunsAGeneration() {
    final LoopFixture fixture = new LoopFixture(dir).script(BOTH, 1, okAnswer(GOOD));

    final GenerateResult result =
        new DefaultGenerationService().generate(Answers.request(false, false), fixture.env());

    assertThat(result.clauses())
        .extracting(ClauseResult::status)
        .containsExactly(ClauseStatus.ACCEPTED, ClauseStatus.ACCEPTED);
    assertThat(Runs.managed(fixture)).contains(GOOD);
    assertThat(result.report().json()).contains("\"format\" : 1");
  }
}
