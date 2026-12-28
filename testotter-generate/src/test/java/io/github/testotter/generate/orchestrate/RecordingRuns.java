package io.github.testotter.generate.orchestrate;

import io.github.testotter.spi.lang.LanguageAdapter;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

/** Wraps a fixture's language adapter and records the test IDs of every run. */
final class RecordingRuns {

  private final List<String> ids = new ArrayList<>();

  private RecordingRuns() {}

  static RecordingRuns wrap(final LoopFixture fixture) {
    final RecordingRuns runs = new RecordingRuns();
    final LanguageAdapter delegate = fixture.language;
    fixture.language =
        (LanguageAdapter)
            Proxy.newProxyInstance(
                Thread.currentThread().getContextClassLoader(),
                new Class<?>[] {LanguageAdapter.class},
                (proxy, method, args) -> {
                  if ("run".equals(method.getName())) {
                    @SuppressWarnings("unchecked")
                    final List<String> tests = (List<String>) args[0];
                    runs.ids.addAll(tests);
                  }
                  try {
                    return method.invoke(delegate, args);
                  } catch (InvocationTargetException e) {
                    throw e.getCause();
                  }
                });
    return runs;
  }

  List<String> ids() {
    return List.copyOf(ids);
  }
}
