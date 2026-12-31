package io.github.testotter.core.spec;

import io.github.testotter.model.Level;
import io.github.testotter.model.Pending;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Typed values of a spec's front matter (LLD §5.2).
 *
 * @param formatVersion value of {@code testotter}, currently always 1
 * @param level the spec level
 * @param subject class under test; present for unit specs
 * @param driver {@code @TestotterDriver} name; present for integration specs
 * @param probes {@code @TestotterProbe} names
 * @param fixtures {@code @TestotterFixtures} names
 * @param steering rule-set IDs added for this spec
 * @param tags tags for filtering and reports
 * @param environment free text that CI uses to select specs
 * @param idPrefix clause ID prefix for new clauses
 * @param testClass override of the generated class name
 * @param contextBodies whether the subject's method bodies are sent to the agent
 * @param pending marks every clause of the spec as pending
 * @param unknownKeys keys the format does not define, in file order
 * @param keyLines 1-based line of every top-level key, in file order
 */
public record FrontMatter(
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
    List<UnknownKey> unknownKeys,
    Map<String, Integer> keyLines) {

  /** Rejects missing components and copies the collections. */
  public FrontMatter {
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
    unknownKeys = List.copyOf(unknownKeys);
    keyLines = Collections.unmodifiableMap(new LinkedHashMap<>(keyLines));
  }
}
