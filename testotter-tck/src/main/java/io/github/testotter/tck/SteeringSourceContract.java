package io.github.testotter.tck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import io.github.testotter.core.steering.RuleSet;
import io.github.testotter.core.steering.SteeringParser;
import io.github.testotter.spi.steering.RuleSetDocument;
import io.github.testotter.spi.steering.SteeringSource;
import io.github.testotter.spi.steering.SteeringSourceContext;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Contract for a {@link SteeringSource} (LLD §29): besides the generic checks of {@link
 * ExtensionContract}, every document parses with the core steering parser, rule-set IDs are unique
 * within the source, and loading is deterministic.
 */
// The checks are public: they are API that extension projects inherit from another package.
@SuppressWarnings("PMD.JUnitJupiterTestShouldBePackagePrivate")
public abstract class SteeringSourceContract extends ExtensionContract<SteeringSource> {

  /** Creates the contract. */
  protected SteeringSourceContract() {
    super();
  }

  /**
   * Returns the steering source under test.
   *
   * @return the steering source under test
   */
  @Override
  protected abstract SteeringSource extension();

  /**
   * Returns the context the source loads with. Override it to point at a fixture project.
   *
   * @return by default, the current working directory as project directory
   */
  protected SteeringSourceContext context() {
    return new SteeringSourceContext(Path.of("").toAbsolutePath());
  }

  /** The source declares its layer. */
  @Test
  public void layerIsDeclared() {
    assertThat(extension().layer()).as("layer").isNotNull();
  }

  /** Every document is a valid steering file for the core parser. */
  @Test
  public void documentsParseWithTheCoreParser() {
    for (final RuleSetDocument document : extension().load(context())) {
      assertThatCode(() -> SteeringParser.parse(document))
          .as("steering document %s", document.origin())
          .doesNotThrowAnyException();
    }
  }

  /** No two documents of the source define the same rule set. */
  @Test
  public void ruleSetIdsAreUnique() {
    final List<String> ids =
        extension().load(context()).stream().map(SteeringParser::parse).map(RuleSet::id).toList();

    assertThat(ids).as("rule-set IDs").doesNotHaveDuplicates();
  }

  /** Loading twice returns the same documents in the same order. */
  @Test
  public void loadingIsDeterministic() {
    final SteeringSource source = extension();

    assertThat(source.load(context())).as("second load").isEqualTo(source.load(context()));
  }
}
