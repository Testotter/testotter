package io.github.testotter.gradle.dsl;

import org.gradle.api.Action;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Nested;

/** {@code agent}: the generation and review agents and the budget (LLD §26.1). */
public abstract class AgentSpec {

  /** Creates the block; Gradle instantiates it. */
  public AgentSpec() {
    // Managed type: Gradle implements the properties and creates the nested blocks.
  }

  /**
   * {@code agent.maxAttempts}.
   *
   * @return the attempts per clause
   */
  public abstract Property<Integer> getMaxAttempts();

  /**
   * {@code agent.generate}.
   *
   * @return the block
   */
  @Nested
  public abstract AgentRoleSpec getGenerate();

  /**
   * Configures {@code agent.generate}.
   *
   * @param action the configuration
   */
  public void generate(final Action<? super AgentRoleSpec> action) {
    action.execute(getGenerate());
  }

  /**
   * {@code agent.review}.
   *
   * @return the block
   */
  @Nested
  public abstract AgentRoleSpec getReview();

  /**
   * Configures {@code agent.review}.
   *
   * @param action the configuration
   */
  public void review(final Action<? super AgentRoleSpec> action) {
    action.execute(getReview());
  }

  /**
   * {@code agent.budget}.
   *
   * @return the block
   */
  @Nested
  public abstract BudgetSpec getBudget();

  /**
   * Configures {@code agent.budget}.
   *
   * @param action the configuration
   */
  public void budget(final Action<? super BudgetSpec> action) {
    action.execute(getBudget());
  }
}
