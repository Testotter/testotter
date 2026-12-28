package io.github.testotter.engine;

import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import io.github.testotter.spi.generate.GenerateRequest;
import io.github.testotter.spi.generate.GenerateResult;
import io.github.testotter.spi.generate.GenerationEnvironment;
import io.github.testotter.spi.generate.GenerationService;
import io.github.testotter.spi.report.ReportDocument;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/** A generation service that records its calls and answers with fixed clause results. */
final class RecordingGeneration implements GenerationService {

  static final String JSON = "{\n  \"format\" : 1\n}\n";

  final List<GenerateRequest> requests = new ArrayList<>();
  final List<GenerationEnvironment> environments = new ArrayList<>();
  final List<ClauseResult> results = new ArrayList<>();
  Consumer<GenerationEnvironment> during = env -> {};

  RecordingGeneration answer(final ClauseStatus status, final String detail) {
    results.add(
        new ClauseResult(
            "specs/refund.md",
            new ClauseId("REFUND-00" + (results.size() + 1)),
            status,
            Optional.ofNullable(detail)));
    return this;
  }

  @Override
  public GenerateResult generate(
      final GenerateRequest request, final GenerationEnvironment environment) {
    requests.add(request);
    environments.add(environment);
    during.accept(environment);
    return new GenerateResult(
        results, new Usage(150, 50, new BigDecimal("0.02")), new ReportDocument(JSON));
  }
}
