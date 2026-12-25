package io.github.testotter.spi.agent;

/** Kind of agent adapter (LLD §14). */
public enum AgentKind {
  /** Testotter runs the loop and calls a raw model. */
  MODEL,
  /** Testotter delegates to an agent CLI and validates what it writes. */
  CLI_AGENT
}
