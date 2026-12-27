package io.github.testotter.gradle.dsl;

import org.gradle.api.provider.Property;

/** {@code agent.budget} (LLD §26.1). */
public abstract class BudgetSpec {

  /** Creates the block; Gradle instantiates it. */
  public BudgetSpec() {
    // Managed type: Gradle implements the properties.
  }

  /**
   * {@code agent.budget.maxCostUsd}.
   *
   * @return the limit in US dollars
   */
  public abstract Property<Double> getMaxCostUsd();

  /**
   * {@code agent.budget.maxTokens}.
   *
   * @return the limit
   */
  public abstract Property<Integer> getMaxTokens();

  /**
   * {@code agent.budget.maxClauses}.
   *
   * @return the limit
   */
  public abstract Property<Integer> getMaxClauses();
}
