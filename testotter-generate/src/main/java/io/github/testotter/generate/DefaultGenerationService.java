package io.github.testotter.generate;

import io.github.testotter.spi.generate.GenerateRequest;
import io.github.testotter.spi.generate.GenerateResult;
import io.github.testotter.spi.generate.GenerationEnvironment;
import io.github.testotter.spi.generate.GenerationService;

/**
 * The generation service of the isolated generation class path (LLD §23.9, §25.3): every request
 * runs a new {@link Generator}. Front ends find it with {@link java.util.ServiceLoader}.
 */
public final class DefaultGenerationService implements GenerationService {

  /** Creates the service. */
  public DefaultGenerationService() {
    // Stateless: each request gets its own generator.
  }

  @Override
  public GenerateResult generate(
      final GenerateRequest request, final GenerationEnvironment environment) {
    return new Generator(environment).generate(request);
  }
}
