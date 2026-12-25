package io.github.testotter.spi.credentials;

import java.util.Objects;

/**
 * A resolved credential (LLD §23.7). Its secret is never logged, hashed or audited, and {@link
 * #toString()} does not reveal it.
 *
 * @param name the credential name
 * @param secret the secret value
 */
public record Credential(String name, String secret) {

  /** Rejects missing components. */
  public Credential {
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(secret, "secret");
  }

  /** Returns the name only; the secret is masked. */
  @Override
  public String toString() {
    return "Credential[name=" + name + ", secret=***]";
  }
}
