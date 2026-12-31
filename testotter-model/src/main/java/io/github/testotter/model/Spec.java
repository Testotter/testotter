package io.github.testotter.model;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A parsed spec file: front matter and clauses (LLD §4, §5).
 *
 * @param path repo-relative path with forward slashes
 * @param formatVersion front matter {@code testotter:}
 * @param level the test level
 * @param subject fully qualified class under test (unit level)
 * @param driver name of the driver (integration level)
 * @param probes names of the probes
 * @param fixtures names of the {@code @TestotterFixtures} classes (integration level)
 * @param steering extra steering rule-set IDs for this spec
 * @param tags tags for filtering and reports
 * @param environment free-text environment selector
 * @param idPrefix clause ID prefix for new clauses (lint TOL001)
 * @param testClass override of the generated test class name
 * @param contextBodies whether the subject's method bodies may be sent to the agent (D9 opt-in)
 * @param pending spec-level pending marker for every clause
 * @param clauses the clauses in source order
 */
public record Spec(
    Path path,
    int formatVersion,
    Level level,
    Optional<String> subject,
    Optional<String> driver,
    List<String> probes,
    List<String> fixtures,
    List<String> steering,
    List<String> tags,
    Optional<String> environment,
    Optional<String> idPrefix,
    Optional<String> testClass,
    boolean contextBodies,
    Optional<Pending> pending,
    List<Clause> clauses) {

  /** Rejects missing components and copies the collections. */
  public Spec {
    Objects.requireNonNull(path, "path");
    Objects.requireNonNull(level, "level");
    Objects.requireNonNull(subject, "subject");
    Objects.requireNonNull(driver, "driver");
    probes = List.copyOf(probes);
    fixtures = List.copyOf(fixtures);
    steering = List.copyOf(steering);
    tags = List.copyOf(tags);
    Objects.requireNonNull(environment, "environment");
    Objects.requireNonNull(idPrefix, "idPrefix");
    Objects.requireNonNull(testClass, "testClass");
    Objects.requireNonNull(pending, "pending");
    clauses = List.copyOf(clauses);
  }
}
