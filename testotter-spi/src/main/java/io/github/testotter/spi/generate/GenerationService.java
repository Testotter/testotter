package io.github.testotter.spi.generate;

/**
 * Implemented by {@code testotter-generate} and loaded from the isolated generation class path (LLD
 * §23.9, §25.3). The engine knows only this interface.
 */
// A service boundary, not a lambda target; it may gain operations before SPI 1.0.
@SuppressWarnings("PMD.ImplicitFunctionalInterface")
public interface GenerationService {

  /**
   * Runs one generation operation.
   *
   * @param request what to generate
   * @param environment the project, configuration and enabled extensions
   * @return the outcome per clause and the total usage
   */
  GenerateResult generate(GenerateRequest request, GenerationEnvironment environment);
}
