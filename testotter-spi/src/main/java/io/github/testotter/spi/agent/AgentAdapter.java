package io.github.testotter.spi.agent;

/**
 * A model or agent backend (LLD §14). Created by an {@link AgentAdapterFactory}; every call is
 * wrapped by the engine with policy checks and audit records.
 */
public interface AgentAdapter extends AutoCloseable {

  /**
   * Returns the adapter ID.
   *
   * @return a kebab-case ID such as {@code anthropic}
   */
  String id();

  /**
   * Returns the adapter kind.
   *
   * @return the kind
   */
  AgentKind kind();

  /**
   * Sends one request.
   *
   * @param request the request
   * @return the response with usage
   * @throws AgentException if the call fails after transport retries
   */
  AgentResponse generate(AgentRequest request) throws AgentException;

  /** Releases the adapter's resources (HTTP clients, processes). Throws no checked exceptions. */
  @Override
  void close();
}
