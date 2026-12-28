package io.github.testotter.lang.java;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.platform.engine.DiscoverySelector;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.discovery.DiscoverySelectors;
import org.junit.platform.engine.support.descriptor.MethodSource;
import org.junit.platform.launcher.LauncherDiscoveryRequest;
import org.junit.platform.launcher.LauncherSession;
import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.TestPlan;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;

/**
 * Runs tests with the JUnit Platform Launcher of the user's test runtime class path (LLD §9.5).
 * Internal: {@link TestRunner} defines this class, with its nested classes, from its own bytes in
 * the class loader of the run, so the launcher, engine and tests come from that class loader and
 * the launcher version always matches the user's engine. It uses only JDK types at its boundary,
 * and no other Testotter class. Compiled against the oldest supported launcher API (1.10).
 */
public final class LauncherBridge {

  /** Result key: the test ID. */
  public static final String ID = "id";

  /** Result key: {@code PASSED}, {@code FAILED} or {@code SKIPPED}. */
  public static final String STATUS = "status";

  /** Result key: the run time in nanoseconds. */
  public static final String NANOS = "nanos";

  /** Result key: the failure message (optional). */
  public static final String MESSAGE = "message";

  /** Result key: the stack trace, at most {@link #TRACE_LINES} lines (optional). */
  public static final String TRACE = "trace";

  /** Stack trace lines kept (LLD §9.5). */
  public static final int TRACE_LINES = 40;

  private static final String PASSED = "PASSED";
  private static final String FAILED = "FAILED";
  private static final String SKIPPED = "SKIPPED";

  private LauncherBridge() {}

  /**
   * Runs the tests and returns one result per ID, in the order of {@code testIds}.
   *
   * @param testIds test IDs such as {@code com.acme.FooSpecTest#bar} or {@code Outer$Inner#m}
   * @param config JUnit configuration parameters
   * @return one map per ID with the keys of this class
   */
  // The defining class loader is the run's class loader, by design (see the class comment).
  @SuppressWarnings("PMD.UseProperClassLoader")
  public static List<Map<String, String>> run(
      final List<String> testIds, final Map<String, String> config) {
    final ClassLoader loader = LauncherBridge.class.getClassLoader();
    final Map<String, Target> targets = new LinkedHashMap<>();
    final List<DiscoverySelector> selectors = new ArrayList<>();
    for (final String id : testIds) {
      if (!targets.containsKey(id)) {
        final Optional<Target> target = Target.resolve(id, loader);
        target.ifPresent(t -> selectors.add(DiscoverySelectors.selectMethod(t.type, t.method)));
        targets.put(id, target.orElse(null));
      }
    }
    if (!selectors.isEmpty()) {
      final LauncherDiscoveryRequest request =
          LauncherDiscoveryRequestBuilder.request()
              .selectors(selectors)
              .configurationParameters(config)
              .build();
      final Listener listener = new Listener(targets);
      try (LauncherSession session = LauncherFactory.openSession()) {
        session.getLauncher().execute(request, listener);
      }
    }
    final List<Map<String, String>> results = new ArrayList<>();
    for (final String id : testIds) {
      final Target target = targets.get(id);
      results.add(
          target == null ? failure(id, 0, "test not found: " + id, null) : target.result(id));
    }
    return results;
  }

  private static Map<String, String> failure(
      final String id, final long nanos, final String message, final String trace) {
    final Map<String, String> result = new HashMap<>();
    result.put(ID, id);
    result.put(STATUS, FAILED);
    result.put(NANOS, Long.toString(nanos));
    result.put(MESSAGE, message);
    if (trace != null) {
      result.put(TRACE, trace);
    }
    return result;
  }

  /**
   * The first {@link #TRACE_LINES} lines of the stack trace, with causes, in the format of {@code
   * Throwable.printStackTrace} without the {@code ... n more} lines, joined with {@code \n}.
   */
  static String trace(final Throwable error) {
    final List<String> lines = new ArrayList<>();
    final Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
    Throwable current = error;
    String prefix = "";
    while (current != null && seen.add(current) && lines.size() < TRACE_LINES) {
      lines.add(prefix + current);
      prefix = "Caused by: ";
      for (final StackTraceElement frame : current.getStackTrace()) {
        lines.add("\tat " + frame);
      }
      current = current.getCause();
    }
    return String.join("\n", lines.subList(0, Math.min(lines.size(), TRACE_LINES)))
        .replaceAll("\r\n|\r", "\n");
  }

  /** One selected test method and what happened to it. */
  private static final class Target {
    private final Class<?> type;
    private final Method method;
    private String status;
    private long nanos;
    private Throwable error;

    private Target(final Class<?> type, final Method method) {
      this.type = type;
      this.method = method;
    }

    /** The class and method of an ID; empty if either does not exist. */
    static Optional<Target> resolve(final String id, final ClassLoader loader) {
      final int hash = id.lastIndexOf('#');
      if (hash <= 0) {
        return Optional.empty();
      }
      final String name = id.substring(hash + 1);
      try {
        final Class<?> type = Class.forName(id.substring(0, hash), false, loader);
        for (final Method candidate : type.getDeclaredMethods()) {
          if (candidate.getName().equals(name)) {
            return Optional.of(new Target(type, candidate));
          }
        }
        return Optional.empty();
      } catch (ClassNotFoundException | LinkageError e) {
        return Optional.empty();
      }
    }

    private static int rank(final String outcome) {
      return PASSED.equals(outcome) ? 0 : SKIPPED.equals(outcome) ? 1 : 2;
    }

    boolean matches(final MethodSource source) {
      return source.getClassName().equals(type.getName())
          && source.getMethodName().equals(method.getName());
    }

    /** Records an outcome; a failure wins over a skip, which wins over a pass. */
    void record(final String outcome, final Throwable cause) {
      if (status == null || rank(outcome) > rank(status)) {
        status = outcome;
        if (cause != null) {
          error = cause;
        }
      }
    }

    Map<String, String> result(final String id) {
      if (status == null) {
        return failure(id, nanos, "test did not run: " + id, null);
      }
      if (FAILED.equals(status) && error != null) {
        return failure(id, nanos, error.toString(), trace(error));
      }
      final Map<String, String> result = new HashMap<>();
      result.put(ID, id);
      result.put(STATUS, status);
      result.put(NANOS, Long.toString(nanos));
      if (error != null) {
        result.put(MESSAGE, error.toString());
      }
      return result;
    }
  }

  /** Maps every finished or skipped node to the selected method it belongs to. */
  private static final class Listener implements TestExecutionListener {
    private final Map<String, Target> targets;
    private final Map<String, Long> started = new HashMap<>();
    private TestPlan plan;

    Listener(final Map<String, Target> targets) {
      this.targets = targets;
    }

    @Override
    public void testPlanExecutionStarted(final TestPlan testPlan) {
      plan = testPlan;
    }

    @Override
    public void executionStarted(final TestIdentifier node) {
      started.put(node.getUniqueId(), System.nanoTime());
    }

    @Override
    public void executionSkipped(final TestIdentifier node, final String reason) {
      for (final Target target : affected(node)) {
        target.record(SKIPPED, null);
      }
    }

    @Override
    public void executionFinished(final TestIdentifier node, final TestExecutionResult result) {
      final Optional<Target> own = target(node);
      if (own.isPresent() && !own.equals(parentTarget(node))) {
        final Long start = started.get(node.getUniqueId());
        own.get().nanos = start == null ? 0 : System.nanoTime() - start;
      }
      final Throwable cause = result.getThrowable().orElse(null);
      final String outcome =
          switch (result.getStatus()) {
            case SUCCESSFUL -> PASSED;
            case ABORTED -> SKIPPED;
            case FAILED -> FAILED;
          };
      if (own.isPresent()) {
        own.get().record(outcome, cause);
      } else if (FAILED.equals(outcome)) {
        // A failing container (e.g. @BeforeAll) fails every selected method below it.
        for (final Target target : affected(node)) {
          target.record(FAILED, cause);
        }
      }
    }

    /** The targets of the node and of every node below it. */
    private List<Target> affected(final TestIdentifier node) {
      final List<Target> found = new ArrayList<>();
      target(node).ifPresent(found::add);
      for (final TestIdentifier child : plan.getDescendants(node)) {
        target(child).filter(t -> !found.contains(t)).ifPresent(found::add);
      }
      return found;
    }

    /** The target of the node or of its nearest ancestor with a matching method source. */
    private Optional<Target> target(final TestIdentifier node) {
      final Optional<Target> own =
          node.getSource()
              .filter(MethodSource.class::isInstance)
              .map(MethodSource.class::cast)
              .flatMap(this::find);
      return own.isPresent() ? own : parentTarget(node);
    }

    private Optional<Target> parentTarget(final TestIdentifier node) {
      return plan.getParent(node).flatMap(this::target);
    }

    private Optional<Target> find(final MethodSource source) {
      return targets.values().stream().filter(t -> t != null && t.matches(source)).findFirst();
    }
  }
}
