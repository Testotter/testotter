package io.github.testotter.engine.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.TestotterException;
import org.assertj.core.api.AbstractThrowableAssert;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ConfigFileErrorTest {

  static AbstractThrowableAssert<?, ? extends Throwable> assertInvalid(final String yaml) {
    return assertThatThrownBy(() -> ConfigFixtures.parse(yaml))
        .isInstanceOf(TestotterException.class)
        .hasFieldOrPropertyWithValue("code", "TOE-601")
        .hasMessageStartingWith("invalid configuration testotter.yaml:\n");
  }

  @Test
  void unknownKeyIsReportedWithItsLine() {
    assertInvalid("testotter: 1\nlayout:\n  mainSource: [src]\n")
        .hasMessageContaining("testotter.yaml:3: unknown key layout.mainSource");
  }

  @Test
  void wrongTypeIsReportedWithItsLine() {
    assertInvalid("testotter: 1\n\ncoverage:\n  html: maybe\n")
        .hasMessageContaining("testotter.yaml:4: coverage.html: expected true or false");
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "agent: { maxAttempts: 0 }|agent.maxAttempts: expected a whole number of at least 1, found 0",
        "agent: { maxAttempts: 1.5 }|agent.maxAttempts: expected a whole number of at least 1",
        "agent: { maxAttempts: 0x10 }|agent.maxAttempts: expected a whole number of at least 1",
        "agent: { budget: { maxCostUsd: -1 } }|agent.budget.maxCostUsd: expected a number of at least 0",
        "agent: { budget: { maxCostUsd: .inf } }|agent.budget.maxCostUsd: expected a number of at least 0",
        "agent: { budget: { maxCostUsd: '5' } }|agent.budget.maxCostUsd: expected a number of at least 0",
        "coverage: { minStrong: 1.5 }|coverage.minStrong: expected a number from 0 to 1, found 1.5",
        "coverage: { minStrong: -0.1 }|coverage.minStrong: expected a number from 0 to 1",
        "coverage: { minPassing: true }|coverage.minPassing: expected a number from 0 to 1",
        "coverage: { minPassing: .nan }|coverage.minPassing: expected a number from 0 to 1",
        "verify: { inputsChanged: error }|verify.inputsChanged: expected one of warn, fail, found error",
        "generate: { integrationPackage: org.my-service }|generate.integrationPackage: expected a package name, such as org.acme.integ, found org.my-service",
        "generate: { integrationPackage: 'org..integ' }|generate.integrationPackage: expected a package name, such as org.acme.integ, found org..integ",
        "generate: { integrationPackage: [org] }|generate.integrationPackage: expected a package name, such as org.acme.integ",
        "language: [java]|language: expected a value",
        "language:|language: expected a value",
        "specs: specs|specs: expected a list of values",
        "specs: [[a]]|specs: expected a list of values",
        "specs: [~]|specs: expected a list of values",
        "agent: { generate: { settings: [model] } }|agent.generate.settings: expected a map of values",
        "agent: { generate: { settings: { model: [a] } } }|agent.generate.settings: expected a map of values",
        "agent: { generate: { settings: { [a]: b } } }|agent.generate.settings: expected a map of values",
        "layout: [src]|layout: expected a mapping",
        "extensions: { my-ext: true }|extensions.my-ext: expected a mapping",
        "extensions: { My_Ext: { settings: {} } }|unknown key extensions.My_Ext",
        "extensions: { my-ext: { enabled: true } }|unknown key extensions.my-ext.enabled",
        "extensions: { enabled: { settings: {} } }|extensions.enabled: expected a list of values"
      })
  void invalidValueIsReportedWithLineTwo(final String entry, final String message) {
    assertInvalid("testotter: 1\n" + entry.replace("\\n", "\n") + "\n")
        .hasMessageContaining("testotter.yaml:2: " + message);
  }

  @Test
  void nonScalarKeyIsReported() {
    assertInvalid("testotter: 1\n? [a]\n: b\n")
        .hasMessageContaining("testotter.yaml:2: expected a key name");
  }

  @Test
  void duplicateKeyIsReported() {
    assertInvalid("testotter: 1\nlanguage: java\nlanguage: kotlin\n")
        .hasMessageContaining("testotter.yaml:3: duplicate key language");
  }
}
