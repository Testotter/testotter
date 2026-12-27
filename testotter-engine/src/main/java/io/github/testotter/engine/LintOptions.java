package io.github.testotter.engine;

/**
 * Options of {@link TestotterEngine#lint}.
 *
 * @param fix whether to apply the auto-fixes to the spec files, then lint again
 */
public record LintOptions(boolean fix) {}
