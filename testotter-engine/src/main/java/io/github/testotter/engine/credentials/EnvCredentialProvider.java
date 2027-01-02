package io.github.testotter.engine.credentials;

import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * Built-in credential provider reading environment variables (LLD §23.7). A credential name maps to
 * a variable by splitting camel case and replacing {@code .} and {@code -} with {@code _}, in upper
 * case: {@code anthropic.apiKey} reads {@code ANTHROPIC_API_KEY}. The settings {@code
 * extensions.env.settings} map a name to another variable, such as {@code anthropic.apiKey:
 * MY_KEY}. An unset or blank variable resolves to empty.
 */
public final class EnvCredentialProvider implements CredentialProvider {

  /** The extension ID. */
  public static final String EXTENSION_ID = "env";

  private static final Pattern VARIABLE = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

  private final UnaryOperator<String> environment;
  private Map<String, String> variables = Map.of();

  /** Creates the provider over the process environment, as {@code ServiceLoader} does. */
  public EnvCredentialProvider() {
    this(System::getenv);
  }

  /**
   * Creates the provider over another environment.
   *
   * @param environment returns the value of a variable, or {@code null} if it is not set
   */
  public EnvCredentialProvider(final UnaryOperator<String> environment) {
    this.environment = Objects.requireNonNull(environment, "environment");
  }

  /**
   * Returns the variable a credential name maps to without settings.
   *
   * @param name the credential name, such as {@code anthropic.apiKey}
   * @return the variable name, such as {@code ANTHROPIC_API_KEY}
   */
  public static String variable(final String name) {
    final StringBuilder variable = new StringBuilder(name.length() + 4);
    char previous = '_';
    for (int i = 0; i < name.length(); i++) {
      final char c = name.charAt(i);
      if (c == '.' || c == '-') {
        variable.append('_');
      } else {
        if (Character.isUpperCase(c)
            && (Character.isLowerCase(previous) || Character.isDigit(previous))) {
          variable.append('_');
        }
        variable.append(c);
      }
      previous = c;
    }
    return variable.toString().toUpperCase(Locale.ROOT);
  }

  @Override
  public String id() {
    return EXTENSION_ID;
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  /**
   * Reads the name-to-variable mappings.
   *
   * @param context the settings: credential name to variable name
   * @throws IllegalArgumentException if a variable name is not a valid environment variable name
   */
  @Override
  public void init(final ExtensionContext context) {
    context
        .settings()
        .forEach((name, variable) -> {
          if (!VARIABLE.matcher(variable).matches()) {
            throw new IllegalArgumentException(
                "credential " + name + " maps to an invalid variable name: " + variable);
          }
        });
    variables = Map.copyOf(context.settings());
  }

  @Override
  public Optional<Credential> resolve(final String name) {
    Objects.requireNonNull(name, "name");
    final String value = environment.apply(variables.getOrDefault(name, variable(name)));
    return value == null || value.isBlank()
        ? Optional.empty()
        : Optional.of(new Credential(name, value));
  }
}
