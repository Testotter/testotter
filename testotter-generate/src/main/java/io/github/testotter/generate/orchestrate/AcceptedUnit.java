package io.github.testotter.generate.orchestrate;

import io.github.testotter.generate.prompt.AgentAnswer;
import io.github.testotter.spi.lang.GeneratedFile;
import io.github.testotter.spi.lang.TestOutcome;
import java.util.List;
import java.util.Objects;

/**
 * The validated answer of a unit, not yet merged or written (LLD §10.5, §10.6).
 *
 * @param file the generated class at its planned path
 * @param answer the agent's answer
 * @param adapterId the agent adapter
 * @param modelId the model that wrote it
 * @param templateId the prompt template
 * @param outcomes the test outcomes, empty if the tests were not run
 * @param ran whether the tests were run
 */
public record AcceptedUnit(
    GeneratedFile file,
    AgentAnswer answer,
    String adapterId,
    String modelId,
    String templateId,
    List<TestOutcome> outcomes,
    boolean ran) {

  /** Rejects missing components and copies the outcomes. */
  public AcceptedUnit {
    Objects.requireNonNull(file, "file");
    Objects.requireNonNull(answer, "answer");
    Objects.requireNonNull(adapterId, "adapterId");
    Objects.requireNonNull(modelId, "modelId");
    Objects.requireNonNull(templateId, "templateId");
    outcomes = List.copyOf(outcomes);
  }
}
