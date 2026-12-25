package io.github.testotter.spi.agent;

import io.github.testotter.spi.TestotterExtension;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.util.Map;

/** Creates {@link AgentAdapter}s; discovered as an extension (LLD §14, §23.1). */
public interface AgentAdapterFactory extends TestotterExtension {

  /**
   * Creates an adapter.
   *
   * @param settings the adapter settings from {@code testotter.yaml}
   * @param credentials the credential provider chain; adapters never read credentials directly
   * @return a new adapter
   */
  AgentAdapter create(Map<String, String> settings, CredentialProvider credentials);
}
