package io.github.testotter.engine.credentials;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.engine.config.TestotterConfig;
import io.github.testotter.engine.extension.ExtensionRegistry;
import io.github.testotter.engine.extension.ExtensionSetup;
import io.github.testotter.engine.extension.ExtensionSource;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.TestotterExtension;
import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EnvCredentialProviderTest {

  private static final Map<String, String> ENV =
      Map.of("ANTHROPIC_API_KEY", "sk-anthropic", "MY_KEY", "sk-mine", "EMPTY_KEY", "  ");

  private static EnvCredentialProvider provider(final Map<String, String> settings) {
    final EnvCredentialProvider provider = new EnvCredentialProvider(ENV::get);
    provider.init(new ExtensionContext(EnvCredentialProvider.EXTENSION_ID, settings));
    return provider;
  }

  @ParameterizedTest
  @CsvSource({
    "anthropic.apiKey, ANTHROPIC_API_KEY",
    "aws.default, AWS_DEFAULT",
    "my-org.serviceToken, MY_ORG_SERVICE_TOKEN",
    "openAI.key, OPEN_AI_KEY",
    "v2Key, V2_KEY",
    "API_KEY, API_KEY"
  })
  void namesMapToUpperSnakeCaseVariables(final String name, final String variable) {
    assertThat(EnvCredentialProvider.variable(name)).isEqualTo(variable);
  }

  @Test
  void resolvesTheDerivedVariable() {
    assertThat(provider(Map.of()).resolve("anthropic.apiKey"))
        .contains(new Credential("anthropic.apiKey", "sk-anthropic"));
  }

  @Test
  void settingsMapANameToAnotherVariable() {
    assertThat(provider(Map.of("anthropic.apiKey", "MY_KEY")).resolve("anthropic.apiKey"))
        .contains(new Credential("anthropic.apiKey", "sk-mine"));
  }

  @Test
  void unsetAndBlankVariablesAreEmpty() {
    final EnvCredentialProvider provider = provider(Map.of("blank", "EMPTY_KEY"));

    assertThat(provider.resolve("aws.default")).isEmpty();
    assertThat(provider.resolve("blank")).isEmpty();
  }

  @Test
  void rejectsAnInvalidVariableName() {
    assertThatThrownBy(() -> provider(Map.of("anthropic.apiKey", "MY KEY")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("credential anthropic.apiKey maps to an invalid variable name: MY KEY");
  }

  @Test
  void isABuiltInFoundByServiceLoader() {
    final ExtensionRegistry registry =
        ExtensionRegistry.load(
            new TestotterConfig.Extensions(List.of(), List.of(), Map.of()),
            setup(ExtensionSource.builtIn(Thread.currentThread().getContextClassLoader())));

    assertThat(registry.extensions(CredentialProvider.class))
        .extracting(TestotterExtension::id)
        .contains(EnvCredentialProvider.EXTENSION_ID);
  }

  @Test
  void invalidSettingsStopTheRegistry() {
    assertThatThrownBy(() ->
            ExtensionRegistry.load(
                new TestotterConfig.Extensions(
                    List.of(), List.of(), Map.of("env", Map.of("anthropic.apiKey", "1KEY"))),
                setup(ExtensionSource.builtIn(Thread.currentThread().getContextClassLoader()))))
        .isInstanceOf(TestotterException.class)
        .hasMessageContaining("extension env failed to initialise")
        .extracting(e -> ((TestotterException) e).code())
        .isEqualTo("TOE-614");
  }

  @Test
  void theDefaultConstructorReadsTheProcessEnvironment() {
    final EnvCredentialProvider provider = new EnvCredentialProvider();
    provider.init(new ExtensionContext(EnvCredentialProvider.EXTENSION_ID, Map.of()));

    assertThat(provider.resolve("testotter.unsetCredentialForTests")).isEqualTo(Optional.empty());
  }

  private static ExtensionSetup setup(final ExtensionSource source) {
    return new ExtensionSetup("0.1", List.of(), Set.of(), List.of(source));
  }
}
