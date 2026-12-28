package io.github.testotter.lang.java;

import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.TestOutcome;
import io.github.testotter.spi.lang.TestRunResult;
import io.github.testotter.spi.lang.TestStatus;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Runs compiled tests in process (LLD §9.5). A {@link URLClassLoader} over the class output and the
 * test runtime class path, with the platform class loader as parent, loads the tests, the user's
 * JUnit Platform and {@link LauncherBridge}; it is the context class loader during the run and is
 * closed afterwards, so no JAR or class file stays open.
 */
final class TestRunner {

  private static final String TIMEOUT_KEY = "junit.jupiter.execution.timeout.default";

  /**
   * JUnit configuration of a run (LLD §9.5): the per-test timeout, on a thread that can be
   * abandoned.
   *
   * @param timeout the default timeout of each test
   * @return the configuration parameters
   */
  static Map<String, String> config(final Duration timeout) {
    return Map.of(
        TIMEOUT_KEY,
        timeout.toMillis() + " ms",
        "junit.jupiter.execution.timeout.thread.mode.default",
        "SEPARATE_THREAD");
  }

  private static final String LAUNCHER = "org.junit.platform.launcher.core.LauncherFactory";

  private final Consumer<URLClassLoader> closed;

  /**
   * Creates a runner.
   *
   * @param closed called with each run's class loader after it is closed (tests observe it)
   */
  TestRunner(final Consumer<URLClassLoader> closed) {
    this.closed = closed;
  }

  TestRunResult run(
      final List<String> testIds, final ProjectLayout layout, final Duration timeout) {
    final List<Path> path = new ArrayList<>();
    path.add(layout.outputDir());
    path.addAll(layout.testRuntimeClasspath());
    final RunClassLoader loader = new RunClassLoader(urls(path));
    try (loader) {
      return new TestRunResult(outcomes(withContext(loader, testIds, config(timeout))));
    } catch (IOException e) {
      throw new UncheckedIOException("cannot close the test class loader", e);
    } finally {
      closed.accept(loader);
    }
  }

  // The context class loader is part of the JUnit Platform's contract (engines, configuration).
  @SuppressWarnings("PMD.DoNotUseThreads")
  private static List<Map<String, String>> withContext(
      final RunClassLoader loader, final List<String> testIds, final Map<String, String> config) {
    final Thread thread = Thread.currentThread();
    final ClassLoader previous = thread.getContextClassLoader();
    thread.setContextClassLoader(loader);
    try {
      return invoke(loader, testIds, config);
    } finally {
      thread.setContextClassLoader(previous);
    }
  }

  private static List<Map<String, String>> invoke(
      final RunClassLoader loader, final List<String> testIds, final Map<String, String> config) {
    final Method run;
    try {
      loader.loadClass(LAUNCHER);
      run =
          loader.loadClass(LauncherBridge.class.getName()).getMethod("run", List.class, Map.class);
    } catch (ClassNotFoundException | LinkageError e) {
      throw JavaErrors.noPlatform(LAUNCHER + " cannot be loaded (" + e + ")", e);
    } catch (NoSuchMethodException e) {
      // The bridge is part of this adapter and always has the method.
      throw new IllegalStateException(e);
    }
    try {
      @SuppressWarnings("unchecked")
      final List<Map<String, String>> results =
          (List<Map<String, String>>) run.invoke(null, List.copyOf(testIds), config);
      return results;
    } catch (InvocationTargetException e) {
      throw JavaErrors.noPlatform(String.valueOf(e.getCause()), e.getCause());
    } catch (IllegalAccessException e) {
      // The bridge class and method are public.
      throw new IllegalStateException(e);
    }
  }

  private static List<TestOutcome> outcomes(final List<Map<String, String>> results) {
    return results.stream()
        .map(r ->
            new TestOutcome(
                r.get(LauncherBridge.ID),
                TestStatus.valueOf(r.get(LauncherBridge.STATUS)),
                Duration.ofNanos(Long.parseLong(r.get(LauncherBridge.NANOS))),
                Optional.ofNullable(r.get(LauncherBridge.MESSAGE)),
                Optional.ofNullable(r.get(LauncherBridge.TRACE))))
        .toList();
  }

  private static URL[] urls(final List<Path> path) {
    final URL[] urls = new URL[path.size()];
    for (int i = 0; i < urls.length; i++) {
      try {
        urls[i] = path.get(i).toUri().toURL();
      } catch (MalformedURLException e) {
        // A file URI is always a valid URL.
        throw new IllegalStateException(e);
      }
    }
    return urls;
  }

  /**
   * The class loader of one run. {@link LauncherBridge} and its nested classes are defined from the
   * adapter's own class files, so they link against the JUnit Platform of this class loader.
   */
  static final class RunClassLoader extends URLClassLoader {

    private static final String BRIDGE = LauncherBridge.class.getName();

    static {
      registerAsParallelCapable();
    }

    RunClassLoader(final URL... urls) {
      super(urls, getPlatformClassLoader());
    }

    @Override
    protected Class<?> findClass(final String name) throws ClassNotFoundException {
      if (!name.equals(BRIDGE) && !name.startsWith(BRIDGE + "$")) {
        return super.findClass(name);
      }
      final String file = name.substring(name.lastIndexOf('.') + 1) + ".class";
      try (InputStream in = TestRunner.class.getResourceAsStream(file)) {
        if (in == null) {
          throw new ClassNotFoundException(name);
        }
        final byte[] bytes = in.readAllBytes();
        // The adapter's protection domain: the class comes from the adapter's JAR.
        return defineClass(name, bytes, 0, bytes.length, TestRunner.class.getProtectionDomain());
      } catch (IOException e) {
        throw new ClassNotFoundException(name, e);
      }
    }
  }
}
