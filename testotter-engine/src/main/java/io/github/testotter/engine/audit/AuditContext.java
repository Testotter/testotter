package io.github.testotter.engine.audit;

import java.time.Clock;
import java.util.Objects;

/**
 * What every audit record of a run shares (LLD §28.2).
 *
 * @param clock the clock for the record timestamps
 * @param testotterVersion the Testotter version
 * @param user the OS user or CI identity, from the engine environment
 * @param projectId the project
 */
public record AuditContext(Clock clock, String testotterVersion, String user, String projectId) {

  /** Rejects missing components. */
  public AuditContext {
    Objects.requireNonNull(clock, "clock");
    Objects.requireNonNull(testotterVersion, "testotterVersion");
    Objects.requireNonNull(user, "user");
    Objects.requireNonNull(projectId, "projectId");
  }
}
