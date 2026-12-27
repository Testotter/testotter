package io.github.testotter.engine;

import io.github.testotter.core.lock.Baseline;
import io.github.testotter.core.lock.BaselineService;
import io.github.testotter.core.lock.BaselineStore;
import java.util.Set;
import java.util.TreeSet;

/** {@link TestotterEngine#baseline} (LLD §11.2). */
final class BaselineOperation {

  private BaselineOperation() {}

  static BaselineResult run(final EngineContext context) {
    context.check("baseline");
    final BaselineStore store = context.baselineStore();
    final Set<String> previous = store.read().map(Baseline::tests).orElse(new TreeSet<>());
    final Baseline baseline =
        new BaselineService(context.env().clock())
            .create(context.adapter().discoverTests(context.layout()).tests());
    store.write(baseline);
    return new BaselineResult(
        baseline,
        context.config().verify().orphans().baseline(),
        baseline.tests().stream().filter(test -> !previous.contains(test)).toList(),
        previous.stream().filter(test -> !baseline.tests().contains(test)).toList());
  }
}
